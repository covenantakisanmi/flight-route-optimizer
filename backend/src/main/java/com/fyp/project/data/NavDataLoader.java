package com.fyp.project.data;

import com.fyp.project.model.Waypoint;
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
 * Loads global navigation fixes and navaids from X-Plane data files at startup.
 * Provides in-memory lookup by identifier.
 */
@Component
public class NavDataLoader {

    private static final Logger log = LoggerFactory.getLogger(NavDataLoader.class);

    private List<Waypoint> globalFixes = Collections.emptyList();
    private Map<String, List<Waypoint>> fixesByIdent = Collections.emptyMap();

    @PostConstruct
    public void init() {
        loadFixes();
    }

    private void loadFixes() {
        ClassPathResource resource = new ClassPathResource("data/earth_fix.dat");
        if (!resource.exists()) {
            log.error("earth_fix.dat not found in classpath. Run ./download-data.sh to fetch data files.");
            return;
        }

        List<Waypoint> fixes = new ArrayList<>();
        Map<String, List<Waypoint>> byIdent = new HashMap<>();
        int skipped = 0;

        try (BufferedReader reader = new BufferedReader(
                new InputStreamReader(resource.getInputStream(), StandardCharsets.UTF_8))) {
            String line;
            while ((line = reader.readLine()) != null) {
                line = line.trim();
                // Skip header lines (start with 'I', version info) and EOF marker '99'
                if (line.isEmpty() || line.startsWith("I") || line.startsWith("99")
                        || !Character.isDigit(line.charAt(0)) && line.charAt(0) != '-' && line.charAt(0) != ' ') {
                    // Also skip the version/metadata line (e.g. "600 Version...")
                    if (line.startsWith("6") && line.contains("Version")) continue;
                    continue;
                }

                try {
                    // Format: latitude  longitude  ident [optional region/type fields]
                    String[] parts = line.split("\\s+");
                    if (parts.length < 3) {
                        skipped++;
                        continue;
                    }

                    double lat = Double.parseDouble(parts[0]);
                    double lon = Double.parseDouble(parts[1]);
                    String ident = parts[2];

                    // Skip zero-coordinate entries (placeholder data)
                    if (lat == 0.0 && lon == 0.0) {
                        continue;
                    }

                    Waypoint wp = new Waypoint(ident, lon, lat);
                    wp.setType("FIX");

                    fixes.add(wp);
                    byIdent.computeIfAbsent(ident, k -> new ArrayList<>()).add(wp);
                } catch (NumberFormatException e) {
                    skipped++;
                }
            }
        } catch (IOException e) {
            log.error("Failed to read earth_fix.dat: {}", e.getMessage());
            return;
        }

        this.globalFixes = Collections.unmodifiableList(fixes);
        this.fixesByIdent = Collections.unmodifiableMap(byIdent);

        log.info("Loaded {} fixes ({} unique identifiers) from earth_fix.dat. Skipped {} malformed lines.",
                fixes.size(), byIdent.size(), skipped);
    }

    public List<Waypoint> getGlobalFixes() {
        return globalFixes;
    }

    /**
     * Look up fixes by identifier. Returns all fixes with that ident (may be in different regions).
     * Caller should disambiguate by proximity if needed.
     */
    public List<Waypoint> findByIdent(String ident) {
        return fixesByIdent.getOrDefault(ident.toUpperCase(), Collections.emptyList());
    }

    /**
     * Find the fix closest to the given coordinates among all fixes with the given ident.
     */
    public Optional<Waypoint> findClosest(String ident, double refLat, double refLon) {
        List<Waypoint> candidates = findByIdent(ident);
        if (candidates.isEmpty()) return Optional.empty();
        if (candidates.size() == 1) return Optional.of(candidates.get(0));

        return candidates.stream()
                .min(Comparator.comparingDouble(wp ->
                        Math.pow(wp.getLatitude() - refLat, 2) + Math.pow(wp.getLongitude() - refLon, 2)));
    }

    public int getFixCount() {
        return globalFixes.size();
    }
}
