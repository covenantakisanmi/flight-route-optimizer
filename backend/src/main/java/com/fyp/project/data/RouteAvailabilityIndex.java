package com.fyp.project.data;

import com.fyp.project.model.Airline;
import jakarta.annotation.PostConstruct;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.core.io.ClassPathResource;
import org.springframework.stereotype.Component;

import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.*;

/**
 * Loads airline routes and airline data from OpenFlights at startup.
 * Provides lookups for which destinations are reachable from an origin
 * and which airlines operate a given route pair.
 */
@Component
public class RouteAvailabilityIndex {

    private static final Logger log = LoggerFactory.getLogger(RouteAvailabilityIndex.class);

    private Map<String, Airline> airlinesByIcao = Collections.emptyMap();
    private Map<String, Airline> airlinesByIata = Collections.emptyMap();
    private Map<String, Set<String>> destinationsFromOrigin = Collections.emptyMap();
    private Map<String, Set<String>> airlinesForPair = Collections.emptyMap(); // "DEPT-DEST" -> airline ICAO codes

    @PostConstruct
    public void init() {
        loadAirlines();
        loadRoutes();
    }

    private void loadAirlines() {
        ClassPathResource resource = new ClassPathResource("data/airlines.dat");
        if (!resource.exists()) {
            log.error("airlines.dat not found in classpath. Run ./download-data.sh to fetch data files.");
            return;
        }

        Map<String, Airline> byIcao = new HashMap<>();
        Map<String, Airline> byIata = new HashMap<>();
        int total = 0;
        int active = 0;

        try (BufferedReader reader = new BufferedReader(
                new InputStreamReader(resource.getInputStream(), StandardCharsets.UTF_8))) {
            String line;
            while ((line = reader.readLine()) != null) {
                try {
                    // Format: airline_id, name, alias, iata, icao, callsign, country, active
                    String[] parts = parseCsvLine(line);
                    if (parts.length < 8) continue;
                    total++;

                    String activeFlag = clean(parts[7]);
                    if (!"Y".equalsIgnoreCase(activeFlag)) continue;
                    active++;

                    String name = clean(parts[1]);
                    String iata = clean(parts[3]);
                    String icao = clean(parts[4]);
                    String country = clean(parts[6]);

                    if ((icao == null || icao.isEmpty()) && (iata == null || iata.isEmpty())) continue;

                    Airline airline = new Airline(
                            icao != null ? icao : "",
                            iata != null ? iata : "",
                            name != null ? name : "Unknown",
                            country != null ? country : ""
                    );

                    if (icao != null && !icao.isEmpty()) byIcao.put(icao.toUpperCase(), airline);
                    if (iata != null && !iata.isEmpty()) byIata.put(iata.toUpperCase(), airline);
                } catch (Exception e) {
                    // skip malformed line
                }
            }
        } catch (IOException e) {
            log.error("Failed to read airlines.dat: {}", e.getMessage());
            return;
        }

        this.airlinesByIcao = Collections.unmodifiableMap(byIcao);
        this.airlinesByIata = Collections.unmodifiableMap(byIata);

        log.info("Loaded {} active airlines (out of {} total) from airlines.dat.", active, total);
    }

    private void loadRoutes() {
        ClassPathResource resource = new ClassPathResource("data/routes.dat");
        if (!resource.exists()) {
            log.error("routes.dat not found in classpath. Run ./download-data.sh to fetch data files.");
            return;
        }

        Map<String, Set<String>> destMap = new HashMap<>();
        Map<String, Set<String>> pairMap = new HashMap<>();
        int routeCount = 0;

        try (BufferedReader reader = new BufferedReader(
                new InputStreamReader(resource.getInputStream(), StandardCharsets.UTF_8))) {
            String line;
            while ((line = reader.readLine()) != null) {
                try {
                    // Format: airline_code, airline_id, source_airport, source_airport_id,
                    //         dest_airport, dest_airport_id, codeshare, stops, equipment
                    String[] parts = line.split(",", -1);
                    if (parts.length < 7) continue;

                    String airlineCode = parts[0].trim();
                    String sourceAirport = parts[2].trim();
                    String destAirport = parts[4].trim();
                    String stops = parts[7].trim();

                    // Only include nonstop routes with valid airport codes
                    if (sourceAirport.isEmpty() || destAirport.isEmpty()
                            || "\\N".equals(sourceAirport) || "\\N".equals(destAirport)) continue;
                    if (!"0".equals(stops)) continue;

                    // Normalize to uppercase
                    sourceAirport = sourceAirport.toUpperCase();
                    destAirport = destAirport.toUpperCase();

                    destMap.computeIfAbsent(sourceAirport, k -> new HashSet<>()).add(destAirport);

                    String pairKey = sourceAirport + "-" + destAirport;
                    pairMap.computeIfAbsent(pairKey, k -> new HashSet<>()).add(airlineCode.toUpperCase());

                    routeCount++;
                } catch (Exception e) {
                    // skip malformed line
                }
            }
        } catch (IOException e) {
            log.error("Failed to read routes.dat: {}", e.getMessage());
            return;
        }

        this.destinationsFromOrigin = Collections.unmodifiableMap(destMap);
        this.airlinesForPair = Collections.unmodifiableMap(pairMap);

        log.info("Loaded {} nonstop routes across {} origin airports from routes.dat.",
                routeCount, destMap.size());
    }

    /**
     * Returns IATA/ICAO codes of airports reachable nonstop from the given origin.
     * Tries the code directly first, then any alternate codes provided.
     */
    public Set<String> getDestinations(String originCode) {
        return destinationsFromOrigin.getOrDefault(originCode.toUpperCase(), Collections.emptySet());
    }

    /**
     * Returns destinations trying multiple code variants (ICAO, IATA).
     */
    public Set<String> getDestinationsMulti(String... codes) {
        Set<String> results = new HashSet<>();
        for (String code : codes) {
            if (code != null && !code.isEmpty()) {
                results.addAll(destinationsFromOrigin.getOrDefault(code.toUpperCase(), Collections.emptySet()));
            }
        }
        return results;
    }

    /**
     * Returns airline codes operating the given route pair.
     */
    public Set<String> getAirlineCodes(String originCode, String destCode) {
        String key = originCode.toUpperCase() + "-" + destCode.toUpperCase();
        return airlinesForPair.getOrDefault(key, Collections.emptySet());
    }

    /**
     * Returns Airline objects for airlines operating the given route pair.
     */
    public List<Airline> getAirlines(String originCode, String destCode) {
        Set<String> codes = getAirlineCodes(originCode, destCode);
        List<Airline> result = new ArrayList<>();
        for (String code : codes) {
            Airline a = airlinesByIcao.get(code);
            if (a == null) a = airlinesByIata.get(code);
            if (a != null && !result.contains(a)) result.add(a);
        }
        result.sort(Comparator.comparing(Airline::name));
        return result;
    }

    public Optional<Airline> findAirline(String code) {
        Airline a = airlinesByIcao.get(code.toUpperCase());
        if (a == null) a = airlinesByIata.get(code.toUpperCase());
        return Optional.ofNullable(a);
    }

    public boolean routeExists(String originCode, String destCode) {
        return !getAirlineCodes(originCode, destCode).isEmpty();
    }

    public int getRouteCount() {
        return airlinesForPair.size();
    }

    public int getAirlineCount() {
        return airlinesByIcao.size();
    }

    // --- CSV parsing ---

    private static String[] parseCsvLine(String line) {
        List<String> fields = new ArrayList<>();
        boolean inQuotes = false;
        StringBuilder current = new StringBuilder();

        for (int i = 0; i < line.length(); i++) {
            char c = line.charAt(i);
            if (c == '"') {
                inQuotes = !inQuotes;
            } else if (c == ',' && !inQuotes) {
                fields.add(current.toString());
                current.setLength(0);
            } else {
                current.append(c);
            }
        }
        fields.add(current.toString());
        return fields.toArray(new String[0]);
    }

    private static String clean(String s) {
        if (s == null) return null;
        s = s.trim();
        if (s.startsWith("\"") && s.endsWith("\"")) s = s.substring(1, s.length() - 1);
        if (s.equals("\\N") || s.equals("-") || s.equals("N/A") || s.isEmpty()) return null;
        return s;
    }
}
