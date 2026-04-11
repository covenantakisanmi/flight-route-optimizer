package com.fyp.project.service;

import com.fyp.project.model.UpperAirSample;
import com.fyp.project.model.Waypoint;
import org.json.JSONArray;
import org.json.JSONObject;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;

import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.net.HttpURLConnection;
import java.net.URI;
import java.net.URL;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.time.temporal.ChronoUnit;
import java.util.*;
import java.util.concurrent.*;

/**
 * Fetches upper-air weather data from the Open-Meteo free forecast API.
 * Uses multi-location batch requests (comma-separated lat/lon) to minimize
 * HTTP round-trips, with parallel execution for large waypoint sets.
 */
@Service
public class UpperAirWeatherService {

    private static final Logger log = LoggerFactory.getLogger(UpperAirWeatherService.class);
    private static final String BASE_URL = "https://api.open-meteo.com/v1/forecast";
    private static final int CONNECT_TIMEOUT_MS = 10_000;
    private static final int READ_TIMEOUT_MS = 30_000;

    // Pressure levels for CAT detection (hPa)
    private static final int LOWER_LEVEL = 300; // ~FL300 (~9,164 m)
    private static final int UPPER_LEVEL = 250; // ~FL340 (~10,363 m)

    // Open-Meteo supports up to ~50 locations per request
    private static final int BATCH_SIZE = 50;
    // Keep parallelism low to avoid 429 rate limiting from Open-Meteo free tier
    private static final int THREAD_POOL_SIZE = 2;
    // Retry settings for 429 responses
    private static final int MAX_RETRIES = 3;
    private static final long RETRY_BASE_DELAY_MS = 1500;

    /**
     * Fetch upper-air data for a single waypoint at a given time.
     */
    public Optional<UpperAirSample> fetchUpperAirData(Waypoint waypoint, LocalDateTime forecastTime) {
        return fetchUpperAirData(waypoint.getLatitude(), waypoint.getLongitude(), forecastTime);
    }

    /**
     * Fetch upper-air data for a coordinate at a given time.
     */
    public Optional<UpperAirSample> fetchUpperAirData(double latitude, double longitude, LocalDateTime forecastTime) {
        try {
            String url = buildUrl(latitude, longitude, forecastTime);
            String json = sendRequest(url);
            return parseResponse(json, latitude, longitude, forecastTime);
        } catch (IOException e) {
            log.warn("Open-Meteo request failed for ({}, {}): {}", latitude, longitude, e.getMessage());
            return Optional.empty();
        }
    }

    /**
     * Batch fetch upper-air data for multiple waypoints using multi-location API calls
     * executed in parallel. Returns a map from waypoint ID to UpperAirSample.
     */
    public Map<String, UpperAirSample> fetchBatch(List<Waypoint> waypoints, LocalDateTime departureTime, double cruiseSpeedKmh) {
        // Filter to waypoints with valid coordinates
        List<Waypoint> validWaypoints = waypoints.stream()
                .filter(wp -> !Double.isNaN(wp.getLatitude()) && !Double.isNaN(wp.getLongitude())
                        && wp.getLatitude() != 0 && wp.getLongitude() != 0)
                .toList();

        if (validWaypoints.isEmpty()) {
            return Collections.emptyMap();
        }

        // Split into batches of BATCH_SIZE
        List<List<Waypoint>> batches = new ArrayList<>();
        for (int i = 0; i < validWaypoints.size(); i += BATCH_SIZE) {
            batches.add(validWaypoints.subList(i, Math.min(i + BATCH_SIZE, validWaypoints.size())));
        }

        log.info("Fetching weather for {} waypoints in {} batches ({} threads)",
                validWaypoints.size(), batches.size(), Math.min(THREAD_POOL_SIZE, batches.size()));

        Map<String, UpperAirSample> results = new ConcurrentHashMap<>();
        ExecutorService executor = Executors.newFixedThreadPool(Math.min(THREAD_POOL_SIZE, batches.size()));

        try {
            List<Future<?>> futures = new ArrayList<>();
            for (List<Waypoint> batch : batches) {
                futures.add(executor.submit(() -> {
                    try {
                        Map<String, UpperAirSample> batchResults = fetchMultiLocation(batch, departureTime);
                        results.putAll(batchResults);
                    } catch (Exception e) {
                        log.warn("Batch weather fetch failed: {}", e.getMessage());
                    }
                }));
            }

            // Wait for all batches to complete (max 60 seconds)
            for (Future<?> future : futures) {
                try {
                    future.get(60, TimeUnit.SECONDS);
                } catch (TimeoutException e) {
                    log.warn("Weather batch timed out after 60s");
                    future.cancel(true);
                } catch (Exception e) {
                    log.warn("Weather batch failed: {}", e.getMessage());
                }
            }
        } finally {
            executor.shutdownNow();
        }

        log.info("Fetched upper-air data for {}/{} waypoints", results.size(), validWaypoints.size());
        return results;
    }

    /**
     * Fetch weather for multiple waypoints in a single Open-Meteo API call
     * using comma-separated latitude/longitude parameters.
     * Retries on HTTP 429 with exponential backoff.
     */
    private Map<String, UpperAirSample> fetchMultiLocation(List<Waypoint> waypoints, LocalDateTime departureTime) throws IOException {
        Map<String, UpperAirSample> results = new LinkedHashMap<>();

        if (waypoints.isEmpty()) return results;

        String url = buildMultiLocationUrl(waypoints, departureTime);
        String json = sendRequestWithRetry(url);

        // Multi-location response is an array of individual responses
        // (single location returns a plain object)
        if (waypoints.size() == 1) {
            Waypoint wp = waypoints.get(0);
            LocalDateTime overflightTime = wp.getTimestamp() != null ? wp.getTimestamp() : departureTime;
            parseResponse(json, wp.getLatitude(), wp.getLongitude(), overflightTime)
                    .ifPresent(s -> results.put(wp.getId(), s));
        } else {
            JSONArray responses = new JSONArray(json);
            for (int i = 0; i < responses.length() && i < waypoints.size(); i++) {
                Waypoint wp = waypoints.get(i);
                LocalDateTime overflightTime = wp.getTimestamp() != null ? wp.getTimestamp() : departureTime;
                try {
                    JSONObject responseObj = responses.getJSONObject(i);
                    parseSingleResponse(responseObj, wp.getLatitude(), wp.getLongitude(), overflightTime)
                            .ifPresent(s -> results.put(wp.getId(), s));
                } catch (Exception e) {
                    log.debug("Failed to parse weather for waypoint {}: {}", wp.getId(), e.getMessage());
                }
            }
        }

        return results;
    }

    /**
     * Build a multi-location URL with comma-separated coordinates.
     */
    private String buildMultiLocationUrl(List<Waypoint> waypoints, LocalDateTime forecastTime) {
        String date = forecastTime.toLocalDate().toString();

        StringBuilder lats = new StringBuilder();
        StringBuilder lons = new StringBuilder();
        for (int i = 0; i < waypoints.size(); i++) {
            if (i > 0) {
                lats.append(",");
                lons.append(",");
            }
            lats.append(String.format(Locale.US, "%.4f", waypoints.get(i).getLatitude()));
            lons.append(String.format(Locale.US, "%.4f", waypoints.get(i).getLongitude()));
        }

        return String.format(Locale.US,
                "%s?latitude=%s&longitude=%s" +
                "&hourly=temperature_%dhPa,windspeed_%dhPa,winddirection_%dhPa,geopotential_height_%dhPa" +
                ",temperature_%dhPa,windspeed_%dhPa,winddirection_%dhPa,geopotential_height_%dhPa" +
                "&start_date=%s&end_date=%s&timeformat=iso8601",
                BASE_URL, lats, lons,
                LOWER_LEVEL, LOWER_LEVEL, LOWER_LEVEL, LOWER_LEVEL,
                UPPER_LEVEL, UPPER_LEVEL, UPPER_LEVEL, UPPER_LEVEL,
                date, date);
    }

    String buildUrl(double lat, double lon, LocalDateTime forecastTime) {
        String date = forecastTime.toLocalDate().toString();
        return String.format(Locale.US,
                "%s?latitude=%.4f&longitude=%.4f" +
                "&hourly=temperature_%dhPa,windspeed_%dhPa,winddirection_%dhPa,geopotential_height_%dhPa" +
                ",temperature_%dhPa,windspeed_%dhPa,winddirection_%dhPa,geopotential_height_%dhPa" +
                "&start_date=%s&end_date=%s&timeformat=iso8601",
                BASE_URL, lat, lon,
                LOWER_LEVEL, LOWER_LEVEL, LOWER_LEVEL, LOWER_LEVEL,
                UPPER_LEVEL, UPPER_LEVEL, UPPER_LEVEL, UPPER_LEVEL,
                date, date);
    }

    /**
     * Send request with retry and exponential backoff on HTTP 429.
     */
    private String sendRequestWithRetry(String apiUrl) throws IOException {
        for (int attempt = 0; attempt <= MAX_RETRIES; attempt++) {
            try {
                return sendRequest(apiUrl);
            } catch (IOException e) {
                if (e.getMessage().contains("429") && attempt < MAX_RETRIES) {
                    long delay = RETRY_BASE_DELAY_MS * (1L << attempt); // exponential: 1.5s, 3s, 6s
                    log.debug("Rate limited (429), retrying in {}ms (attempt {}/{})", delay, attempt + 1, MAX_RETRIES);
                    try { Thread.sleep(delay); } catch (InterruptedException ie) { Thread.currentThread().interrupt(); throw e; }
                } else {
                    throw e;
                }
            }
        }
        throw new IOException("Open-Meteo request failed after " + MAX_RETRIES + " retries");
    }

    String sendRequest(String apiUrl) throws IOException {
        URL url = URI.create(apiUrl).toURL();
        HttpURLConnection conn = (HttpURLConnection) url.openConnection();
        conn.setRequestMethod("GET");
        conn.setConnectTimeout(CONNECT_TIMEOUT_MS);
        conn.setReadTimeout(READ_TIMEOUT_MS);

        int status = conn.getResponseCode();
        if (status != 200) {
            throw new IOException("Open-Meteo returned HTTP " + status);
        }

        StringBuilder sb = new StringBuilder();
        try (BufferedReader reader = new BufferedReader(new InputStreamReader(conn.getInputStream()))) {
            String line;
            while ((line = reader.readLine()) != null) {
                sb.append(line);
            }
        }
        return sb.toString();
    }

    Optional<UpperAirSample> parseResponse(String json, double lat, double lon, LocalDateTime targetTime) {
        try {
            JSONObject root = new JSONObject(json);
            return parseSingleResponse(root, lat, lon, targetTime);
        } catch (Exception e) {
            log.warn("Failed to parse Open-Meteo response for ({}, {}): {}", lat, lon, e.getMessage());
            return Optional.empty();
        }
    }

    private Optional<UpperAirSample> parseSingleResponse(JSONObject root, double lat, double lon, LocalDateTime targetTime) {
        try {
            JSONObject hourly = root.getJSONObject("hourly");

            JSONArray times = hourly.getJSONArray("time");
            int bestIdx = findNearestHourIndex(times, targetTime);
            if (bestIdx < 0) return Optional.empty();

            double tempLowerC = getDouble(hourly, "temperature_" + LOWER_LEVEL + "hPa", bestIdx);
            double windSpeedLowerKmh = getDouble(hourly, "windspeed_" + LOWER_LEVEL + "hPa", bestIdx);
            double windDirLower = getDouble(hourly, "winddirection_" + LOWER_LEVEL + "hPa", bestIdx);
            double geoHeightLower = getDouble(hourly, "geopotential_height_" + LOWER_LEVEL + "hPa", bestIdx);

            double tempUpperC = getDouble(hourly, "temperature_" + UPPER_LEVEL + "hPa", bestIdx);
            double windSpeedUpperKmh = getDouble(hourly, "windspeed_" + UPPER_LEVEL + "hPa", bestIdx);
            double windDirUpper = getDouble(hourly, "winddirection_" + UPPER_LEVEL + "hPa", bestIdx);
            double geoHeightUpper = getDouble(hourly, "geopotential_height_" + UPPER_LEVEL + "hPa", bestIdx);

            return Optional.of(UpperAirSample.fromOpenMeteo(
                    lat, lon,
                    tempLowerC, windSpeedLowerKmh, windDirLower, geoHeightLower, LOWER_LEVEL,
                    tempUpperC, windSpeedUpperKmh, windDirUpper, geoHeightUpper, UPPER_LEVEL));

        } catch (Exception e) {
            log.warn("Failed to parse Open-Meteo response for ({}, {}): {}", lat, lon, e.getMessage());
            return Optional.empty();
        }
    }

    private int findNearestHourIndex(JSONArray times, LocalDateTime target) {
        int bestIdx = -1;
        long bestDiff = Long.MAX_VALUE;
        DateTimeFormatter fmt = DateTimeFormatter.ISO_LOCAL_DATE_TIME;

        for (int i = 0; i < times.length(); i++) {
            String timeStr = times.getString(i);
            LocalDateTime t = LocalDateTime.parse(timeStr, fmt);
            long diff = Math.abs(ChronoUnit.MINUTES.between(t, target));
            if (diff < bestDiff) {
                bestDiff = diff;
                bestIdx = i;
            }
        }
        return bestIdx;
    }

    private double getDouble(JSONObject hourly, String key, int index) {
        JSONArray arr = hourly.getJSONArray(key);
        return arr.getDouble(index);
    }
}
