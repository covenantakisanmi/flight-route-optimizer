package com.fyp.project.controller;

import com.fyp.project.data.AirportRepository;
import com.fyp.project.data.RouteAvailabilityIndex;
import com.fyp.project.model.Airline;
import com.fyp.project.model.Airport;
import org.springframework.web.bind.annotation.*;

import java.util.*;
import java.util.stream.Collectors;
import com.fyp.project.model.Airport;

@RestController
@RequestMapping("fyp/lookup")
public class LookupController {

    private final AirportRepository airportRepository;
    private final RouteAvailabilityIndex routeAvailabilityIndex;

    public LookupController(AirportRepository airportRepository, RouteAvailabilityIndex routeAvailabilityIndex) {
        this.airportRepository = airportRepository;
        this.routeAvailabilityIndex = routeAvailabilityIndex;
    }

    /**
     * Search airports by ICAO, IATA, or name prefix.
     * GET /fyp/lookup/airports?query=JFK&limit=20
     */
    @GetMapping("/airports")
    public List<AirportResponse> searchAirports(
            @RequestParam String query,
            @RequestParam(defaultValue = "20") int limit) {
        return airportRepository.searchAirports(query, limit).stream()
                .map(AirportResponse::from)
                .collect(Collectors.toList());
    }

    /**
     * Get destinations reachable from a given origin airport.
     * Accepts ICAO or IATA code (e.g. KJFK or JFK).
     * GET /fyp/lookup/destinations?origin=KJFK
     */
    @GetMapping("/destinations")
    public List<AirportResponse> getDestinations(@RequestParam String origin) {
        // OpenFlights routes.dat uses IATA codes, so resolve ICAO→IATA
        String iata = resolveToIata(origin);
        Set<String> destCodes = routeAvailabilityIndex.getDestinationsMulti(origin, iata);
        List<AirportResponse> results = new ArrayList<>();
        for (String code : destCodes) {
            airportRepository.findByIcao(code)
                    .or(() -> airportRepository.findByIata(code))
                    .map(AirportResponse::from)
                    .ifPresent(results::add);
        }
        results.sort(Comparator.comparing(a -> a.name));
        return results;
    }

    /**
     * Get airlines operating a given route pair.
     * Accepts ICAO or IATA codes.
     * GET /fyp/lookup/airlines?origin=KJFK&destination=EGLL
     */
    @GetMapping("/airlines")
    public List<AirlineResponse> getAirlines(
            @RequestParam String origin,
            @RequestParam String destination) {
        // Try all code combinations since OpenFlights uses IATA codes
        String originIata = resolveToIata(origin);
        String destIata = resolveToIata(destination);

        Set<Airline> airlines = new LinkedHashSet<>();
        for (String o : new String[]{origin, originIata}) {
            for (String d : new String[]{destination, destIata}) {
                if (o != null && d != null) {
                    airlines.addAll(routeAvailabilityIndex.getAirlines(o, d));
                }
            }
        }
        return airlines.stream()
                .sorted(Comparator.comparing(Airline::name))
                .map(AirlineResponse::from)
                .collect(Collectors.toList());
    }

    /**
     * Resolve an ICAO code to its IATA equivalent, or return null if not found.
     */
    private String resolveToIata(String code) {
        if (code == null || code.isEmpty()) return null;
        return airportRepository.findByIcao(code)
                .map(Airport::iata)
                .filter(iata -> iata != null && !iata.isEmpty())
                .orElse(null);
    }

    // --- Response DTOs (simple inner records for now; will move to dto/ package in Phase 3) ---

    public record AirportResponse(String icao, String iata, String name, String country,
                                   double latitude, double longitude, String type) {
        static AirportResponse from(Airport a) {
            return new AirportResponse(a.icao(), a.iata(), a.name(), a.country(),
                    a.latitude(), a.longitude(), a.type());
        }
    }

    public record AirlineResponse(String icao, String iata, String name, String country) {
        static AirlineResponse from(Airline a) {
            return new AirlineResponse(a.icao(), a.iata(), a.name(), a.country());
        }
    }
}
