package com.fyp.project.data;

import com.fyp.project.model.Airport;
import com.fyp.project.util.GeoUtils;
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
import java.util.stream.Collectors;

/**
 * Loads airports from OurAirports CSV at startup.
 * Provides lookup by ICAO, IATA, and prefix search.
 */
@Component
public class AirportRepository {

    private static final Logger log = LoggerFactory.getLogger(AirportRepository.class);

    private Map<String, Airport> byIcao = Collections.emptyMap();
    private Map<String, Airport> byIata = Collections.emptyMap();
    private List<Airport> allAirports = Collections.emptyList();

    @PostConstruct
    public void init() {
        loadAirports();
    }

    private void loadAirports() {
        ClassPathResource resource = new ClassPathResource("data/airports.csv");
        if (!resource.exists()) {
            log.error("airports.csv not found in classpath. Run ./download-data.sh to fetch data files.");
            return;
        }

        Map<String, Airport> icaoMap = new LinkedHashMap<>();
        Map<String, Airport> iataMap = new HashMap<>();
        int skipped = 0;

        try (BufferedReader reader = new BufferedReader(
                new InputStreamReader(resource.getInputStream(), StandardCharsets.UTF_8))) {

            // Skip header
            String header = reader.readLine();
            if (header == null) return;

            String line;
            while ((line = reader.readLine()) != null) {
                try {
                    // OurAirports CSV is quoted. Parse carefully.
                    String[] fields = parseCsvLine(line);
                    if (fields.length < 14) {
                        skipped++;
                        continue;
                    }

                    String type = unquote(fields[2]);
                    // Only load large and medium airports
                    if (!"large_airport".equals(type) && !"medium_airport".equals(type)) {
                        continue;
                    }

                    String ident = unquote(fields[1]);     // ICAO-like ident
                    String name = unquote(fields[3]);
                    double lat = parseDoubleSafe(unquote(fields[4]));
                    double lon = parseDoubleSafe(unquote(fields[5]));
                    int elevation = parseIntSafe(unquote(fields[6]));
                    String country = unquote(fields[8]);
                    String region = unquote(fields[9]);
                    String icao = unquote(fields[12]);
                    String iata = unquote(fields[13]);

                    // Use ident as ICAO if icao field is empty
                    if (icao == null || icao.isEmpty()) icao = ident;
                    if (icao == null || icao.isEmpty()) {
                        skipped++;
                        continue;
                    }

                    Airport airport = new Airport(icao, iata != null ? iata : "", name,
                            country, region, lat, lon, elevation, type);

                    icaoMap.put(icao.toUpperCase(), airport);
                    if (iata != null && !iata.isEmpty()) {
                        iataMap.put(iata.toUpperCase(), airport);
                    }
                } catch (Exception e) {
                    skipped++;
                }
            }
        } catch (IOException e) {
            log.error("Failed to read airports.csv: {}", e.getMessage());
            return;
        }

        this.byIcao = Collections.unmodifiableMap(icaoMap);
        this.byIata = Collections.unmodifiableMap(iataMap);
        this.allAirports = Collections.unmodifiableList(new ArrayList<>(icaoMap.values()));

        log.info("Loaded {} airports ({} with IATA codes) from airports.csv. Skipped {} entries.",
                icaoMap.size(), iataMap.size(), skipped);
    }

    public Optional<Airport> findByIcao(String icao) {
        return Optional.ofNullable(byIcao.get(icao.toUpperCase()));
    }

    public Optional<Airport> findByIata(String iata) {
        return Optional.ofNullable(byIata.get(iata.toUpperCase()));
    }

    /**
     * Search airports by prefix match on ICAO, IATA, or name (case-insensitive).
     */
    public List<Airport> searchAirports(String query, int limit) {
        if (query == null || query.length() < 2) return Collections.emptyList();
        String q = query.toUpperCase();

        // Exact ICAO or IATA match goes first
        List<Airport> results = new ArrayList<>();
        Airport exact = byIcao.get(q);
        if (exact != null) results.add(exact);
        Airport iataExact = byIata.get(q);
        if (iataExact != null && !results.contains(iataExact)) results.add(iataExact);

        // Prefix matches
        for (Airport a : allAirports) {
            if (results.size() >= limit) break;
            if (results.contains(a)) continue;
            if (a.icao().toUpperCase().startsWith(q)
                    || (a.iata() != null && a.iata().toUpperCase().startsWith(q))
                    || a.name().toUpperCase().contains(q)) {
                results.add(a);
            }
        }

        return results.subList(0, Math.min(results.size(), limit));
    }

    /**
     * Find airports within a given radius (nautical miles) from a coordinate.
     */
    public List<Airport> findNearby(double lat, double lon, double radiusNm) {
        return allAirports.stream()
                .filter(a -> GeoUtils.haversineNM(lat, lon, a.latitude(), a.longitude()) <= radiusNm)
                .sorted(Comparator.comparingDouble(a -> GeoUtils.haversineNM(lat, lon, a.latitude(), a.longitude())))
                .collect(Collectors.toList());
    }

    public int getAirportCount() {
        return byIcao.size();
    }

    public List<Airport> getAllAirports() {
        return allAirports;
    }

    // --- CSV parsing helpers ---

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

    private static String unquote(String s) {
        if (s == null) return null;
        s = s.trim();
        if (s.startsWith("\"") && s.endsWith("\"")) {
            s = s.substring(1, s.length() - 1);
        }
        return s.isEmpty() ? null : s;
    }

    private static double parseDoubleSafe(String s) {
        try {
            return s != null ? Double.parseDouble(s) : 0.0;
        } catch (NumberFormatException e) {
            return 0.0;
        }
    }

    private static int parseIntSafe(String s) {
        try {
            return s != null ? Integer.parseInt(s) : 0;
        } catch (NumberFormatException e) {
            return 0;
        }
    }
}
