package com.fyp.project.service;

import com.fyp.project.data.RouteAvailabilityIndex;
import com.fyp.project.model.Airline;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.json.JSONArray;
import org.json.JSONObject;

import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.net.HttpURLConnection;
import java.net.URL;
import java.time.LocalDate;

@Service
public class FlightService {

    private static final Logger log = LoggerFactory.getLogger(FlightService.class);

    @Value("${flightaware.api.key}")
    private String apiKey;

    private final RouteAvailabilityIndex routeAvailabilityIndex;

    private static final String API_URL = "https://aeroapi.flightaware.com/aeroapi/airports/%s/flights/to/%s";

    public FlightService(RouteAvailabilityIndex routeAvailabilityIndex) {
        this.routeAvailabilityIndex = routeAvailabilityIndex;
    }

    public String getFlights(String departureAirport, String destinationAirport, String airline) throws IOException {
        // Build both airline code variants upfront
        String iataCode = resolveToIataAirline(airline);
        log.info("Looking for flights {} -> {} airline={} (IATA={})",
                departureAirport, destinationAirport, airline, iataCode);

        // Try nonstop first, then all flight types
        for (String connectionType : new String[]{"nonstop", "nonstop_and_direct"}) {
            // Try with 7-day window, then 14-day if needed
            for (int daysBack : new int[]{7, 14}) {
                LocalDate end = LocalDate.now();
                LocalDate start = end.minusDays(daysBack);
                String apiUrl = buildApiUrl(departureAirport, destinationAirport,
                        start.toString(), end.toString(), connectionType);

                String response;
                try {
                    response = sendHttpRequest(apiUrl);
                } catch (IOException e) {
                    log.warn("FlightAware request failed ({}d, {}): {}", daysBack, connectionType, e.getMessage());
                    continue;
                }

                // Try ICAO code first, then IATA, then any flight on the route
                String flightId = extractFlightId(response, airline);
                if (flightId == null && iataCode != null && !iataCode.equals(airline)) {
                    flightId = extractFlightId(response, iataCode);
                }
                if (flightId == null) {
                    // Last resort: take ANY flight on this route
                    flightId = extractAnyFlightId(response);
                    if (flightId != null) {
                        log.info("No {} match, using first available flight: {}", airline, flightId);
                    }
                }

                if (flightId != null) {
                    log.info("Found flight: {} ({}d window, {})", flightId, daysBack, connectionType);
                    return flightId;
                }
            }
        }

        log.warn("No flights found for {} -> {} ({})", departureAirport, destinationAirport, airline);
        return null;
    }

    private String resolveToIataAirline(String icaoCode) {
        return routeAvailabilityIndex.findAirline(icaoCode)
                .map(Airline::iata)
                .filter(iata -> iata != null && !iata.isEmpty())
                .orElse(null);
    }

    private String buildApiUrl(String departureAirport, String destinationAirport,
                               String start, String end, String connectionType) {
        String type = "Airline";
        return String.format(API_URL, departureAirport, destinationAirport)
                + String.format("?type=%s&connection=%s&start=%s&end=%s", type, connectionType, start, end);
    }

    private String sendHttpRequest(String apiUrl) throws IOException {
        URL url = new URL(apiUrl);
        HttpURLConnection connection = (HttpURLConnection) url.openConnection();
        connection.setRequestMethod("GET");
        connection.setRequestProperty("x-apikey", apiKey);
        connection.setConnectTimeout(10_000);
        connection.setReadTimeout(15_000);

        int responseCode = connection.getResponseCode();
        if (responseCode != 200) {
            throw new IOException("FlightAware API returned HTTP " + responseCode);
        }

        StringBuilder response = new StringBuilder();
        try (BufferedReader reader = new BufferedReader(new InputStreamReader(connection.getInputStream()))) {
            String line;
            while ((line = reader.readLine()) != null) {
                response.append(line);
            }
        }

        return response.toString();
    }

    private String extractFlightId(String response, String airline) {
        JSONObject jsonResponse = new JSONObject(response);
        JSONArray flights = jsonResponse.getJSONArray("flights");

        for (int i = 0; i < flights.length(); i++) {
            JSONArray segments = flights.getJSONObject(i).getJSONArray("segments");
            for (int j = 0; j < segments.length(); j++) {
                String faFlightId = segments.getJSONObject(j).getString("fa_flight_id");
                if (faFlightId.startsWith(airline)) {
                    return faFlightId;
                }
            }
        }
        return null;
    }

    /**
     * Extract the first available flight ID regardless of airline.
     * Used as a last resort when the specific airline code doesn't match.
     */
    private String extractAnyFlightId(String response) {
        JSONObject jsonResponse = new JSONObject(response);
        JSONArray flights = jsonResponse.getJSONArray("flights");

        if (flights.length() > 0) {
            JSONArray segments = flights.getJSONObject(0).getJSONArray("segments");
            if (segments.length() > 0) {
                return segments.getJSONObject(0).getString("fa_flight_id");
            }
        }
        return null;
    }
}
