package com.fyp.project.controller;

import com.fyp.project.algorithm.NsgaIIOptimizer;
import com.fyp.project.data.NavDataLoader;
import com.fyp.project.dto.*;
import com.fyp.project.service.RouteOptimizationService;
import com.fyp.project.service.FlightService;
import com.fyp.project.service.RouteService;
import com.fyp.project.model.Route;
import com.fyp.project.model.Waypoint;
import com.fyp.project.util.GeoUtils;
import org.json.JSONArray;
import org.json.JSONObject;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.servlet.mvc.method.annotation.SseEmitter;

import java.io.IOException;
import java.util.*;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.Executors;
import java.util.concurrent.ExecutorService;
import java.util.function.Consumer;

@RestController
@RequestMapping("fyp")
public class Controller {

    private static final Logger log = LoggerFactory.getLogger(Controller.class);

    private final FlightService flightService;
    private final RouteService routeService;
    private final RouteOptimizationService routeOptimizationService;
    private final NsgaIIOptimizer nsgaIIOptimizer;
    private final NavDataLoader navDataLoader;
    private final ExecutorService optimizationExecutor = Executors.newFixedThreadPool(4);

    public Controller(FlightService flightService, RouteService routeService,
                      RouteOptimizationService routeOptimizationService,
                      NsgaIIOptimizer nsgaIIOptimizer,
                      NavDataLoader navDataLoader) {
        this.flightService = flightService;
        this.routeService = routeService;
        this.routeOptimizationService = routeOptimizationService;
        this.nsgaIIOptimizer = nsgaIIOptimizer;
        this.navDataLoader = navDataLoader;
    }

    @GetMapping("/route")
    public ResponseEntity<String> getFlights(
            @RequestParam String departureAirport,
            @RequestParam String destinationAirport,
            @RequestParam String airline,
            @RequestParam String departureTime
    ) {
        log.info("Route request: {} -> {} ({})", departureAirport, destinationAirport, airline);
        try {
            String flightDetails = flightService.getFlights(departureAirport, destinationAirport, airline);
            if (flightDetails == null || flightDetails.isEmpty()) {
                log.warn("No matching flight found for {} -> {} ({})", departureAirport, destinationAirport, airline);
                return ResponseEntity.status(404).body(
                        "{\"error\":\"No recent flights found for this airline on this route (checked last 7 days). Try a different airline.\"}");
            }
            String routeDetails = routeService.getRoute(flightDetails);
            // Enrich waypoints that have null coordinates using NavDataLoader
            routeDetails = resolveUnknownWaypoints(routeDetails);
            return ResponseEntity.ok(routeDetails);
        } catch (IOException e) {
            log.error("FlightAware API error: {}", e.getMessage());
            return ResponseEntity.status(502).body(
                    "{\"error\":\"Flight data service temporarily unavailable. Please try again in a moment.\"}");
        }
    }

    /**
     * Stateless optimization endpoint — receives the full route in the request body.
     * Routes to NSGA-II or legacy GA based on the algorithm field.
     */
    @PostMapping("/routes/optimize")
    public ResponseEntity<OptimizeResponse> optimizeRoute(@RequestBody OptimizeRequest request) throws IOException {
        log.info("Optimize request: algorithm={}, altitude={}ft", request.algorithm(), request.cruiseAltitudeFt());

        Route route = RouteOptimizationService.createRouteFromDetails(
                convertRouteResponseToJson(request.originalRoute()),
                request.departureTime(),
                navDataLoader);

        long start = System.currentTimeMillis();

        if ("NSGA-II".equalsIgnoreCase(request.algorithm())) {
            return ResponseEntity.ok(runNsgaII(route, request, start, null));
        } else {
            return ResponseEntity.ok(runLegacyGA(route, request, start));
        }
    }

    /**
     * SSE streaming optimization endpoint — sends real-time progress events.
     */
    @PostMapping(value = "/routes/optimize/stream", produces = MediaType.TEXT_EVENT_STREAM_VALUE)
    public SseEmitter optimizeRouteStream(@RequestBody OptimizeRequest request) {
        SseEmitter emitter = new SseEmitter(300_000L); // 5 minute timeout

        optimizationExecutor.submit(() -> {
            try {
                Route route = RouteOptimizationService.createRouteFromDetails(
                        convertRouteResponseToJson(request.originalRoute()),
                        request.departureTime(),
                        navDataLoader);

                long start = System.currentTimeMillis();

                Consumer<ProgressEvent> progressCallback = (event) -> {
                    try {
                        emitter.send(SseEmitter.event()
                                .name("progress")
                                .data(event, MediaType.APPLICATION_JSON));
                    } catch (IOException e) {
                        log.debug("SSE progress send failed (client may have disconnected)");
                    }
                };

                OptimizeResponse response;
                if ("NSGA-II".equalsIgnoreCase(request.algorithm())) {
                    response = runNsgaII(route, request, start, progressCallback);
                } else {
                    response = runLegacyGA(route, request, start);
                }

                emitter.send(SseEmitter.event()
                        .name("result")
                        .data(response, MediaType.APPLICATION_JSON));
                emitter.complete();

            } catch (Exception e) {
                log.error("SSE optimization failed", e);
                try {
                    emitter.send(SseEmitter.event()
                            .name("error")
                            .data("{\"message\":\"" + e.getMessage().replace("\"", "'") + "\"}", MediaType.APPLICATION_JSON));
                } catch (IOException ignored) {}
                emitter.completeWithError(e);
            }
        });

        return emitter;
    }

    // --- Internal helpers ---

    private OptimizeResponse runNsgaII(Route route, OptimizeRequest request, long startMs,
                                        Consumer<ProgressEvent> progressCallback) throws IOException {
        List<NsgaIIOptimizer.Individual> paretoFront =
                routeOptimizationService.optimizeNsgaII(route, request.cruiseAltitudeFt(), progressCallback);
        long elapsed = System.currentTimeMillis() - startMs;

        NsgaIIOptimizer.Individual recommended = nsgaIIOptimizer.recommendRoute(paretoFront);
        if (recommended == null) {
            throw new IOException("NSGA-II produced no valid solutions");
        }

        // Convert recommended individual to Route for JSON conversion
        Route recommendedRoute = routeOptimizationService.individualToRoute(recommended, route);
        String recommendedJson = routeOptimizationService.convertRouteToJson(recommendedRoute);
        org.json.JSONObject json = new org.json.JSONObject(recommendedJson);
        List<WaypointDTO> fixes = parseFixesFromJson(json);

        // Build Pareto frontier
        List<ParetoPoint> paretoPoints = new ArrayList<>();
        for (NsgaIIOptimizer.Individual ind : paretoFront) {
            boolean isRecommended = (ind == recommended);
            Route indRoute = routeOptimizationService.individualToRoute(ind, route);
            String indJson = routeOptimizationService.convertRouteToJson(indRoute);
            org.json.JSONObject indObj = new org.json.JSONObject(indJson);

            paretoPoints.add(new ParetoPoint(
                    ind.objectives.turbulence(),
                    ind.objectives.distanceNm(),
                    ind.objectives.waypointCount(),
                    isRecommended,
                    isRecommended ? fixes : parseFixesFromJson(indObj)
            ));
        }

        OptimizationMetrics metrics = new OptimizationMetrics(
                "NSGA-II",
                nsgaIIOptimizer.getPopulationSize(),
                nsgaIIOptimizer.getGenerations(),
                elapsed,
                paretoFront.size());

        return new OptimizeResponse(
                json.getString("route_distance"),
                fixes,
                json.getInt("amountOfSevereWaypoints"),
                json.getDouble("averageSeverity"),
                metrics,
                paretoPoints);
    }

    private OptimizeResponse runLegacyGA(Route route, OptimizeRequest request, long startMs) throws IOException {
        String optimizedJson = routeOptimizationService.optimizeRoute(route);
        long elapsed = System.currentTimeMillis() - startMs;

        org.json.JSONObject json = new org.json.JSONObject(optimizedJson);
        List<WaypointDTO> fixes = parseFixesFromJson(json);

        OptimizationMetrics metrics = new OptimizationMetrics("GA", 200, 20, elapsed, 0);

        return new OptimizeResponse(
                json.getString("route_distance"),
                fixes,
                json.getInt("amountOfSevereWaypoints"),
                json.getDouble("averageSeverity"),
                metrics,
                List.of());
    }

    /**
     * Legacy optimization endpoint — kept for backward compatibility.
     */
    @Deprecated
    @GetMapping("/optimized-routeDetails")
    public ResponseEntity<String> getOptimizedRouteDetails(
            @RequestParam String routeJson,
            @RequestParam String departureTime
    ) throws IOException {
        Route route = RouteOptimizationService.createRouteFromDetails(routeJson, departureTime, navDataLoader);
        String optimizedRouteJson = routeOptimizationService.optimizeRoute(route);
        return ResponseEntity.ok(optimizedRouteJson);
    }

    private String convertRouteResponseToJson(RouteResponse routeResponse) {
        org.json.JSONObject json = new org.json.JSONObject();
        json.put("route_distance", routeResponse.routeDistance());

        org.json.JSONArray fixes = new org.json.JSONArray();
        for (WaypointDTO wp : routeResponse.fixes()) {
            org.json.JSONObject fix = new org.json.JSONObject();
            fix.put("name", wp.name());
            fix.put("latitude", wp.latitude());
            fix.put("longitude", wp.longitude());
            fix.put("type", wp.type() != null ? wp.type() : "Fix");
            fixes.put(fix);
        }
        json.put("fixes", fixes);
        return json.toString();
    }

    /**
     * Resolve waypoints with null coordinates using NavDataLoader's earth_fix.dat database.
     * Uses neighboring waypoints' coordinates for geographic disambiguation.
     */
    private String resolveUnknownWaypoints(String routeJson) {
        try {
            JSONObject root = new JSONObject(routeJson);
            if (!root.has("fixes")) return routeJson;

            JSONArray fixes = root.getJSONArray("fixes");
            if (fixes.length() < 2) return routeJson;

            // Compute route midpoint from first/last fix as fallback reference
            double refLat = 0, refLon = 0;
            JSONObject first = fixes.getJSONObject(0);
            JSONObject last = fixes.getJSONObject(fixes.length() - 1);
            if (!first.isNull("latitude") && !last.isNull("latitude")) {
                refLat = (first.getDouble("latitude") + last.getDouble("latitude")) / 2.0;
                refLon = (first.getDouble("longitude") + last.getDouble("longitude")) / 2.0;
            }

            int resolved = 0, unresolved = 0;
            double lastValidLat = refLat, lastValidLon = refLon;

            for (int i = 0; i < fixes.length(); i++) {
                JSONObject fix = fixes.getJSONObject(i);
                boolean hasLat = !fix.isNull("latitude") && fix.optDouble("latitude", Double.NaN) != Double.NaN;
                boolean hasLon = !fix.isNull("longitude") && fix.optDouble("longitude", Double.NaN) != Double.NaN;

                // Check for valid non-zero coordinates
                if (hasLat && hasLon) {
                    double lat = fix.getDouble("latitude");
                    double lon = fix.getDouble("longitude");
                    if (lat != 0.0 || lon != 0.0) {
                        lastValidLat = lat;
                        lastValidLon = lon;
                        continue;
                    }
                }

                // Waypoint has null/missing coordinates — try to resolve
                String ident = fix.optString("name", "");
                if (ident.isEmpty()) continue;

                Optional<Waypoint> match = navDataLoader.findClosest(ident, lastValidLat, lastValidLon);
                if (match.isPresent()) {
                    Waypoint wp = match.get();
                    fix.put("latitude", wp.getLatitude());
                    fix.put("longitude", wp.getLongitude());
                    lastValidLat = wp.getLatitude();
                    lastValidLon = wp.getLongitude();
                    resolved++;
                    log.debug("Resolved waypoint '{}' -> ({}, {})", ident, wp.getLatitude(), wp.getLongitude());
                } else {
                    unresolved++;
                    log.debug("Could not resolve waypoint '{}'", ident);
                }
            }

            if (resolved > 0 || unresolved > 0) {
                log.info("Waypoint resolution: {} resolved, {} unresolved out of {} total fixes",
                        resolved, unresolved, fixes.length());
            }

            return root.toString();
        } catch (Exception e) {
            log.warn("Failed to resolve waypoints, returning original response: {}", e.getMessage());
            return routeJson;
        }
    }

    private List<WaypointDTO> parseFixesFromJson(org.json.JSONObject json) {
        List<WaypointDTO> fixes = new ArrayList<>();
        org.json.JSONArray arr = json.getJSONArray("fixes");
        for (int i = 0; i < arr.length(); i++) {
            org.json.JSONObject f = arr.getJSONObject(i);
            fixes.add(new WaypointDTO(
                    f.getString("name"),
                    f.getDouble("latitude"),
                    f.getDouble("longitude"),
                    f.optString("type", "Fix"),
                    f.optDouble("distance_this_leg", 0),
                    f.optDouble("outbound_course", 0),
                    f.optDouble("distance_from_origin", 0),
                    f.optDouble("distance_to_destination", 0),
                    f.optDouble("turbulence_severity", 0),
                    f.has("richardson_number") ? f.getDouble("richardson_number") : null,
                    f.has("wind_shear_ms") ? f.getDouble("wind_shear_ms") : null,
                    f.optString("scoring_method", null)
            ));
        }
        return fixes;
    }
}
