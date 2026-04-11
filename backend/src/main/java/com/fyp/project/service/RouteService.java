package com.fyp.project.service;


import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;

import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.net.HttpURLConnection;
import java.net.URL;

@Service
public class RouteService {


    @Value("${flightaware.api.key}")
    private String apiKey;

    private static final String API_URL_TEMPLATE = "https://aeroapi.flightaware.com/aeroapi/flights/%s/route";

    public String getRoute(String flightId) throws IOException {
        String apiUrl = buildApiUrl(flightId);
        return sendHttpRequest(apiUrl);
    }

    private String buildApiUrl(String flightId) {
        return String.format(API_URL_TEMPLATE, flightId);
    }

    private String sendHttpRequest(String apiUrl) throws IOException {
        URL url = new URL(apiUrl);
        HttpURLConnection connection = (HttpURLConnection) url.openConnection();
        connection.setRequestMethod("GET");
        connection.setRequestProperty("x-apikey", apiKey);

        int responseCode = connection.getResponseCode();
        if (responseCode != 200) {
            throw new IOException("FlightAware route API returned HTTP " + responseCode + " for: " + apiUrl);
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
}
