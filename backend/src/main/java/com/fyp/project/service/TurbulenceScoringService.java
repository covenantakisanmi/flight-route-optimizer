package com.fyp.project.service;

import com.fyp.project.algorithm.TurbulenceIndex;
import com.fyp.project.model.UpperAirSample;
import com.fyp.project.model.Waypoint;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;

import java.io.IOException;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;

/**
 * Orchestrates turbulence scoring for route waypoints.
 *
 * Primary method: Richardson-number-based CAT index using Open-Meteo upper-air data.
 * Fallback: legacy surface-weather scorer (WeatherService + TurbulencePrediction).
 */
@Service
public class TurbulenceScoringService {

    private static final Logger log = LoggerFactory.getLogger(TurbulenceScoringService.class);
    private static final double CRUISE_SPEED_KMH = 500.0;

    @Autowired
    private UpperAirWeatherService upperAirService;

    @Autowired
    private WaypointService waypointService;

    /**
     * Score all waypoints using Richardson-number-based CAT index.
     * Falls back to legacy surface-weather scoring for waypoints where upper-air data is unavailable.
     *
     * @param waypoints        waypoints to score (modified in place)
     * @param departureTime    route departure time
     * @param cruiseAltitudeFt cruise altitude in feet (unused currently, levels are 300/250 hPa)
     */
    public void scoreWaypoints(List<Waypoint> waypoints, LocalDateTime departureTime, int cruiseAltitudeFt) {
        log.info("Scoring {} waypoints with Richardson-number CAT index (cruise FL{})",
                waypoints.size(), cruiseAltitudeFt / 100);

        // Fetch upper-air data for all waypoints
        Map<String, UpperAirSample> upperAirData = upperAirService.fetchBatch(waypoints, departureTime, CRUISE_SPEED_KMH);

        int richardsonCount = 0;
        int fallbackCount = 0;
        int failedCount = 0;

        for (Waypoint wp : waypoints) {
            UpperAirSample sample = upperAirData.get(wp.getId());

            if (sample != null) {
                // Primary: Richardson number scoring
                try {
                    double score = TurbulenceIndex.computeScore(sample);
                    double ri = TurbulenceIndex.computeRichardsonNumber(sample);
                    double shear = TurbulenceIndex.computeWindShearMs(sample);

                    wp.setTurbulenceSeverity(score);
                    wp.setRichardsonNumber(ri);
                    wp.setWindShearMs(shear);
                    wp.setScoringMethod("RICHARDSON");
                    richardsonCount++;
                } catch (Exception e) {
                    log.warn("Richardson scoring failed for {}: {}", wp.getId(), e.getMessage());
                    fallbackScore(wp);
                    fallbackCount++;
                }
            } else {
                // Fallback: legacy surface-weather scoring
                fallbackScore(wp);
                if ("SURFACE_WEATHER".equals(wp.getScoringMethod())) {
                    fallbackCount++;
                } else {
                    failedCount++;
                }
            }
        }

        log.info("Scoring complete: {} Richardson, {} surface-weather fallback, {} defaulted",
                richardsonCount, fallbackCount, failedCount);
    }

    private void fallbackScore(Waypoint wp) {
        try {
            waypointService.calculateTurbulence(wp);
            wp.setScoringMethod("SURFACE_WEATHER");
        } catch (IOException e) {
            log.warn("Fallback weather scoring also failed for {}: {}", wp.getId(), e.getMessage());
            wp.setTurbulenceSeverity(50.0); // Default moderate
            wp.setScoringMethod("DEFAULT");
        }
    }
}
