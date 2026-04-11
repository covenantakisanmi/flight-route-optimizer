package com.fyp.project.service;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fyp.project.model.WeatherData;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;

import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.net.HttpURLConnection;
import java.net.URL;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.time.temporal.ChronoUnit;

@Deprecated(since = "2.0", forRemoval = false)
@Service
public class WeatherService {

    @Value("${weather.api.key}")
    private String API_KEY;
    private static final String API_URL = "https://api.weatherapi.com/v1/forecast.json";

    public String fetchWeatherData(double latitude, double longitude, LocalDateTime dateTime) throws IOException {
        String apiUrl = buildApiUrl(latitude, longitude, dateTime);
        return sendHttpRequest(apiUrl);
    }

    private String buildApiUrl(double latitude, double longitude, LocalDateTime dateTime) {
        String date = dateTime.toLocalDate().toString();
        return String.format("%s?key=%s&q=%.4f,%.4f&dt=%s&days=2&aqi=no&alerts=no",
                API_URL, API_KEY, latitude, longitude, date);
    }

    private String sendHttpRequest(String apiUrl) throws IOException {
        URL url = new URL(apiUrl);
        HttpURLConnection connection = (HttpURLConnection) url.openConnection();
        connection.setRequestMethod("GET");
        connection.setConnectTimeout(10000);
        connection.setReadTimeout(10000);

        int responseCode = connection.getResponseCode();
        if (responseCode != 200) {
            throw new IOException("Weather API returned HTTP " + responseCode + " for URL: " + apiUrl);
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

    public WeatherData getWeatherData(double latitude, double longitude, LocalDateTime time) throws IOException {
        String jsonResponse = fetchWeatherData(latitude, longitude, time);
        ObjectMapper objectMapper = new ObjectMapper();
        JsonNode rootNode = objectMapper.readTree(jsonResponse);

        JsonNode forecastDaysNode = rootNode.path("forecast").path("forecastday");
        DateTimeFormatter formatter = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm");

        // Find the nearest hourly forecast across all forecast days
        JsonNode bestNode = null;
        long bestDiff = Long.MAX_VALUE;

        for (JsonNode forecastDayNode : forecastDaysNode) {
            JsonNode hourNodeArray = forecastDayNode.path("hour");

            for (JsonNode hourNode : hourNodeArray) {
                String nodeTime = hourNode.path("time").asText();
                LocalDateTime nodeDateTime = LocalDateTime.parse(nodeTime, formatter);

                long diff = Math.abs(ChronoUnit.MINUTES.between(nodeDateTime, time));
                if (diff < bestDiff) {
                    bestDiff = diff;
                    bestNode = hourNode;
                }
            }
        }

        if (bestNode == null) {
            return null;
        }

        double windKph = bestNode.path("wind_kph").asDouble();
        double gustKph = bestNode.path("gust_kph").asDouble();
        double pressureMb = bestNode.path("pressure_mb").asDouble();
        int humidity = bestNode.path("humidity").asInt();
        int cloud = bestNode.path("cloud").asInt();
        int chanceOfRain = bestNode.path("chance_of_rain").asInt(0);
        int chanceOfSnow = bestNode.path("chance_of_snow").asInt(0);
        double visKm = bestNode.path("vis_km").asDouble();
        double uv = bestNode.path("uv").asDouble();
        double precipMm = bestNode.path("precip_mm").asDouble();
        double snowCm = bestNode.path("snow_cm").asDouble(0);

        return new WeatherData(windKph, gustKph, pressureMb, humidity, cloud, chanceOfRain, chanceOfSnow, visKm, uv, precipMm, snowCm);
    }
}
