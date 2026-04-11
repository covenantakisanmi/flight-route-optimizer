package com.fyp.project.service;

import com.fyp.project.algorithm.*;
import com.fyp.project.data.NavDataLoader;
import com.fyp.project.dto.ProgressEvent;
import com.fyp.project.model.Route;
import com.fyp.project.model.Waypoint;
import com.fyp.project.util.GeoUtils;
import org.json.JSONArray;
import org.json.JSONObject;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;

import java.io.IOException;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.util.*;
import java.util.function.Consumer;

@Service
public class RouteOptimizationService {

    private static final Logger log = LoggerFactory.getLogger(RouteOptimizationService.class);
    private static final double AVERAGE_SPEED_KMH = 500.0;
    private static final double TURBULENCE_FILTER_THRESHOLD = 80.0;

    @Autowired
    private WaypointService waypointService;

    @Autowired
    private NavDataLoader navDataLoader;

    @Autowired
    private TurbulenceScoringService turbulenceScoringService;

    @Autowired
    private NsgaIIOptimizer nsgaIIOptimizer;

    public String optimizeRoute(Route r) throws IOException {
        Route optimized = optimizeTheRoute(r);
        return convertRouteToJson(optimized);
    }

    public static Route createRouteFromDetails(String routeDetailsJson, String departureTime) {
        return createRouteFromDetails(routeDetailsJson, departureTime, null);
    }

    public static Route createRouteFromDetails(String routeDetailsJson, String departureTime, NavDataLoader navDataLoader) {
        JSONObject routeDetails = new JSONObject(routeDetailsJson);

        JSONArray fixes = routeDetails.getJSONArray("fixes");
        String departureAirport = fixes.getJSONObject(0).getString("name");
        String destinationAirport = fixes.getJSONObject(fixes.length() - 1).getString("name");

        double[] deptLatLon = {
                fixes.getJSONObject(0).getDouble("latitude"),
                fixes.getJSONObject(0).getDouble("longitude")
        };
        double[] destLatLon = {
                fixes.getJSONObject(fixes.length() - 1).getDouble("latitude"),
                fixes.getJSONObject(fixes.length() - 1).getDouble("longitude")
        };

        double distance = Double.parseDouble(routeDetails.getString("route_distance").split(" ")[0]);

        // Track last valid coordinates for geographic disambiguation
        double lastValidLat = deptLatLon[0];
        double lastValidLon = deptLatLon[1];
        int resolved = 0, skipped = 0;

        List<Waypoint> waypoints = new ArrayList<>();
        for (int i = 1; i < fixes.length() - 1; i++) {
            JSONObject fix = fixes.getJSONObject(i);
            double lat = fix.optDouble("latitude", Double.NaN);
            double lon = fix.optDouble("longitude", Double.NaN);
            boolean isNull = fix.isNull("latitude") || fix.isNull("longitude");
            boolean isNaN = Double.isNaN(lat) || Double.isNaN(lon);
            boolean isZero = (lat == 0.0 && lon == 0.0);

            if (isNull || isNaN || isZero) {
                // Try to resolve using NavDataLoader
                if (navDataLoader != null) {
                    String ident = fix.getString("name");
                    Optional<Waypoint> match = navDataLoader.findClosest(ident, lastValidLat, lastValidLon);
                    if (match.isPresent()) {
                        Waypoint wp = match.get();
                        lat = wp.getLatitude();
                        lon = wp.getLongitude();
                        resolved++;
                        log.debug("Resolved waypoint '{}' -> ({}, {}) in createRouteFromDetails", ident, lat, lon);
                    } else {
                        skipped++;
                        continue;
                    }
                } else {
                    skipped++;
                    continue;
                }
            }

            Waypoint waypoint = new Waypoint(
                    fix.getString("name"),
                    lon,
                    lat
            );
            waypoint.setType(fix.optString("type", "Fix"));
            waypoints.add(waypoint);
            lastValidLat = lat;
            lastValidLon = lon;
        }

        Route route = new Route(waypoints, deptLatLon, destLatLon);
        route.setDeparture_airport(departureAirport);
        route.setDestination_airport(destinationAirport);
        route.setDistance(distance);

        LocalTime time = LocalTime.parse(departureTime);
        LocalDateTime resultDateTime = LocalDateTime.now().with(time);
        route.setTakeoff_Time(resultDateTime);

        log.info("Created route: {} -> {} with {} waypoints (resolved: {}, skipped: {})",
                departureAirport, destinationAirport, waypoints.size(), resolved, skipped);
        return route;
    }

    /**
     * Convert an NSGA-II Individual to a Route object for JSON conversion.
     */
    public Route individualToRoute(NsgaIIOptimizer.Individual individual, Route initRoute) {
        Route r = new Route(individual.waypoints, initRoute.getDept_airport_Lat_Lon(), initRoute.getDest_airport_Lat_Lon());
        r.setDeparture_airport(initRoute.getDeparture_airport());
        r.setDestination_airport(initRoute.getDestination_airport());
        // Distance will be calculated in convertRouteToJson
        return r;
    }

    public int getNumberOfSevereWP(Route route) {
        int amount = 0;
        for (Waypoint wp : route.getWaypoints()) {
            if (wp.getTurbulenceSeverity() > 75) {
                amount++;
            }
        }
        return amount;
    }

    public double getAvgSeverity(Route route) {
        double total = 0;
        for (Waypoint wp : route.getWaypoints()) {
            total += wp.getTurbulenceSeverity();
        }
        return route.getWaypoints().isEmpty() ? 0 : total / route.getWaypoints().size();
    }

    public Route optimizeTheRoute(Route initRoute) throws IOException {
        List<Waypoint> wp = initRoute.getWaypoints();
        double[][] wps = new double[wp.size()][2];
        for (int i = 0; i < wp.size(); i++) {
            wps[i][0] = wp.get(i).getLatitude();
            wps[i][1] = wp.get(i).getLongitude();
        }

        double[][] boundary = BoundaryCreationAlgorithm.constructRectangleBoundary(
                wps, 1, initRoute.getDept_airport_Lat_Lon(), initRoute.getDest_airport_Lat_Lon());

        List<Waypoint> explorationWaypoints = ExplorationWaypointsQuery.filterWaypoints(
                navDataLoader.getGlobalFixes(), boundary);
        log.info("Filtered {} exploration waypoints within boundary from {} global fixes",
                explorationWaypoints.size(), navDataLoader.getFixCount());

        Set<String> ids = new HashSet<>();
        for (Waypoint w : explorationWaypoints) ids.add(w.getId());
        for (Waypoint w : wp) {
            if (ids.add(w.getId())) {
                explorationWaypoints.add(w);
            }
        }

        TimeStampAlgorithm.setWaypointsTimestamps(initRoute, explorationWaypoints, AVERAGE_SPEED_KMH);

        log.info("Calculating turbulence for {} waypoints...", explorationWaypoints.size());
        turbulenceScoringService.scoreWaypoints(explorationWaypoints, initRoute.getTakeoff_Time(), 35000);
        explorationWaypoints.removeIf(w -> w.getTurbulenceSeverity() > TURBULENCE_FILTER_THRESHOLD);
        log.info("Weather analysis complete. {} waypoints remaining after filtering", explorationWaypoints.size());

        List<Route> optimals = GeneticAlgorithm.optimizeRoutes(initRoute, explorationWaypoints, 7);
        Route optimalRoute = AStarSearch.findOptimalRoute(optimals);

        optimalRoute.setDept_airport_Lat_Lon(initRoute.getDept_airport_Lat_Lon());
        optimalRoute.setDeparture_airport(initRoute.getDeparture_airport());
        optimalRoute.setDest_airport_Lat_Lon(initRoute.getDest_airport_Lat_Lon());
        optimalRoute.setDestination_airport(initRoute.getDestination_airport());

        log.info("Optimal route: {} -> {} with {} waypoints",
                optimalRoute.getDeparture_airport(), optimalRoute.getDestination_airport(), optimalRoute.getWaypoints().size());

        return optimalRoute;
    }

    /**
     * NSGA-II multi-objective optimization returning Pareto frontier.
     * Original version without progress callback.
     */
    public List<NsgaIIOptimizer.Individual> optimizeNsgaII(Route initRoute, int cruiseAltitudeFt) throws IOException {
        return optimizeNsgaII(initRoute, cruiseAltitudeFt, null);
    }

    /**
     * NSGA-II multi-objective optimization with real-time progress reporting.
     */
    public List<NsgaIIOptimizer.Individual> optimizeNsgaII(Route initRoute, int cruiseAltitudeFt,
                                                            Consumer<ProgressEvent> progressCallback) throws IOException {
        Consumer<ProgressEvent> progress = progressCallback != null ? progressCallback : (e) -> {};

        progress.accept(new ProgressEvent("CORRIDOR", "Building route corridor..."));

        List<Waypoint> wp = initRoute.getWaypoints();
        double[][] wps = new double[wp.size()][2];
        for (int i = 0; i < wp.size(); i++) {
            wps[i][0] = wp.get(i).getLatitude();
            wps[i][1] = wp.get(i).getLongitude();
        }

        double[][] boundary = BoundaryCreationAlgorithm.constructRectangleBoundary(
                wps, 1, initRoute.getDept_airport_Lat_Lon(), initRoute.getDest_airport_Lat_Lon());

        progress.accept(new ProgressEvent("FILTERING", "Filtering exploration waypoints..."));

        List<Waypoint> explorationWaypoints = ExplorationWaypointsQuery.filterWaypoints(
                navDataLoader.getGlobalFixes(), boundary);
        log.info("NSGA-II: Filtered {} exploration waypoints", explorationWaypoints.size());

        Set<String> ids = new HashSet<>();
        for (Waypoint w : explorationWaypoints) ids.add(w.getId());
        for (Waypoint w : wp) {
            if (ids.add(w.getId())) explorationWaypoints.add(w);
        }

        progress.accept(new ProgressEvent("FILTERING",
                "Found " + explorationWaypoints.size() + " candidate waypoints",
                explorationWaypoints.size(), navDataLoader.getFixCount()));

        TimeStampAlgorithm.setWaypointsTimestamps(initRoute, explorationWaypoints, AVERAGE_SPEED_KMH);

        progress.accept(new ProgressEvent("WEATHER",
                "Fetching weather data for " + explorationWaypoints.size() + " waypoints...",
                0, explorationWaypoints.size()));

        turbulenceScoringService.scoreWaypoints(explorationWaypoints, initRoute.getTakeoff_Time(), cruiseAltitudeFt);
        explorationWaypoints.removeIf(w -> w.getTurbulenceSeverity() > TURBULENCE_FILTER_THRESHOLD);
        log.info("NSGA-II: {} waypoints after scoring/filtering", explorationWaypoints.size());

        progress.accept(new ProgressEvent("WEATHER",
                "Weather analysis complete. " + explorationWaypoints.size() + " waypoints ready.",
                explorationWaypoints.size(), explorationWaypoints.size()));

        progress.accept(new ProgressEvent("OPTIMIZING", "Starting NSGA-II evolution...", 0, nsgaIIOptimizer.getGenerations()));

        List<NsgaIIOptimizer.Individual> result = nsgaIIOptimizer.optimize(initRoute, explorationWaypoints, progressCallback);

        progress.accept(new ProgressEvent("PATHFINDING", "Selecting optimal route from Pareto frontier..."));

        progress.accept(new ProgressEvent("COMPLETE", "Optimization complete!", result.size(), result.size()));

        return result;
    }

    public String convertRouteToJson(Route route) {
        JSONObject routeJson = new JSONObject();
        routeJson.put("route_distance", String.format("%.1f km", route.getDistance()));
        routeJson.put("amountOfSevereWaypoints", getNumberOfSevereWP(route));
        routeJson.put("averageSeverity", Math.round(getAvgSeverity(route) * 100.0) / 100.0);

        JSONArray fixes = new JSONArray();

        Waypoint departureWaypoint = new Waypoint(
                route.getDeparture_airport(),
                route.getDept_airport_Lat_Lon()[1],
                route.getDept_airport_Lat_Lon()[0]);
        departureWaypoint.setType("Origin Airport");

        Waypoint destinationWaypoint = new Waypoint(
                route.getDestination_airport(),
                route.getDest_airport_Lat_Lon()[1],
                route.getDest_airport_Lat_Lon()[0]);
        destinationWaypoint.setType("Destination Airport");

        List<Waypoint> allPoints = new ArrayList<>();
        allPoints.add(departureWaypoint);
        allPoints.addAll(route.getWaypoints());
        allPoints.add(destinationWaypoint);

        double routeTotalDistance = 0;
        for (int i = 0; i < allPoints.size() - 1; i++) {
            routeTotalDistance += GeoUtils.haversineKM(
                    allPoints.get(i).getLatitude(), allPoints.get(i).getLongitude(),
                    allPoints.get(i + 1).getLatitude(), allPoints.get(i + 1).getLongitude());
        }

        // Update route distance from actual waypoint calculation
        route.setDistance(routeTotalDistance);
        routeJson.put("route_distance", String.format("%.1f km", routeTotalDistance));

        double distanceFromOrigin = 0;
        for (int i = 0; i < allPoints.size(); i++) {
            Waypoint current = allPoints.get(i);
            Waypoint next = i < allPoints.size() - 1 ? allPoints.get(i + 1) : null;

            JSONObject fix = new JSONObject();
            fix.put("name", current.getId());
            fix.put("latitude", current.getLatitude());
            fix.put("longitude", current.getLongitude());
            fix.put("type", current.getType());

            double legDistance = 0;
            if (next != null) {
                legDistance = GeoUtils.haversineKM(current.getLatitude(), current.getLongitude(),
                        next.getLatitude(), next.getLongitude());
                fix.put("distance_this_leg", Math.round(legDistance * 10.0) / 10.0);
                fix.put("outbound_course", Math.round(GeoUtils.initialBearing(
                        current.getLatitude(), current.getLongitude(),
                        next.getLatitude(), next.getLongitude()) * 10.0) / 10.0);
            } else {
                fix.put("distance_this_leg", 0);
                fix.put("outbound_course", 0);
            }

            fix.put("distance_from_origin", Math.round(distanceFromOrigin * 10.0) / 10.0);
            fix.put("distance_to_destination", Math.round((routeTotalDistance - distanceFromOrigin) * 10.0) / 10.0);

            fix.put("turbulence_severity", Math.round(current.getTurbulenceSeverity() * 10.0) / 10.0);
            if (!Double.isNaN(current.getRichardsonNumber())) {
                fix.put("richardson_number", Math.round(current.getRichardsonNumber() * 1000.0) / 1000.0);
            }
            if (!Double.isNaN(current.getWindShearMs())) {
                fix.put("wind_shear_ms", Math.round(current.getWindShearMs() * 10.0) / 10.0);
            }
            if (current.getScoringMethod() != null) {
                fix.put("scoring_method", current.getScoringMethod());
            }

            distanceFromOrigin += legDistance;
            fixes.put(fix);
        }

        routeJson.put("fixes", fixes);
        return routeJson.toString();
    }
}
