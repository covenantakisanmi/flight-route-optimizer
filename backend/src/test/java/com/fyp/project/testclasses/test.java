package com.fyp.project.testclasses;
import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fyp.project.model.WeatherData;
import org.json.JSONArray;
import org.json.JSONObject;

import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.net.HttpURLConnection;
import java.net.URL;
import java.time.LocalDateTime;
import java.time.ZoneOffset;
import java.time.format.DateTimeFormatter;
import java.util.Iterator;

public class test {

    private static final String API_KEY = "b0a7a738d6ce4808a04152051240706";
    private static final String API_URL = "https://api.weatherapi.com/v1/forecast.json";

    // Method to fetch weather data based on waypoint information

    public static String fetchWeatherData(double latitude, double longitude, LocalDateTime dateTime) throws IOException {
        String apiUrl = buildApiUrl(latitude, longitude, dateTime);
        String apiResponse = sendHttpRequest(apiUrl);




        return apiResponse;
    }

    // Method to build the API URL based on coordinates and timestamp
    private static String buildApiUrl(double latitude, double longitude, LocalDateTime dateTime) {
        DateTimeFormatter formatter = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm");
        String formattedDateTime = dateTime.format(formatter);

        return String.format("%s?key=%s&q=%.4f,%.4f&days=2&aqi=no&alerts=no", API_URL, API_KEY, latitude, longitude);
    }

    // Method to send HTTP GET request and fetch API response
    private static String sendHttpRequest(String apiUrl) throws IOException {
        URL url = new URL(apiUrl);
        HttpURLConnection connection = (HttpURLConnection) url.openConnection();

        connection.setRequestMethod("GET");

        BufferedReader reader = new BufferedReader(new InputStreamReader(connection.getInputStream()));
        StringBuilder response = new StringBuilder();
        String line;

        while ((line = reader.readLine()) != null) {
            response.append(line);
        }

        reader.close();
        return response.toString();
    }
    public static WeatherData getWeatherData(double latitude, double longitude, LocalDateTime time) throws IOException {
        String jsonResponse = fetchWeatherData(latitude, longitude, time);

        ObjectMapper objectMapper = new ObjectMapper();
        JsonNode rootNode = objectMapper.readTree(jsonResponse);

        JsonNode forecastNode = rootNode.path("forecast").path("forecastday").get(0).path("hour");
        DateTimeFormatter formatter = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm");

        for (Iterator<JsonNode> it = forecastNode.elements(); it.hasNext(); ) {
            JsonNode hourNode = it.next();
            String nodeTime = hourNode.path("time").asText();
            LocalDateTime nodeDateTime = LocalDateTime.parse(nodeTime, formatter);


            System.out.println(time.toString());
            System.out.println(nodeDateTime.toString());

            if (nodeDateTime.toString().equals(time.toString())) {
                System.out.println("equality found");
                double windKph = hourNode.path("wind_kph").asDouble();
                double gustKph = hourNode.path("gust_kph").asDouble();
                double pressureMb = hourNode.path("pressure_mb").asDouble();
                int humidity = hourNode.path("humidity").asInt();
                int cloud = hourNode.path("cloud").asInt();
                int chanceOfRain = hourNode.path("chance_of_rain").asInt();  // Assuming default value 0
                int chanceOfSnow = hourNode.path("chance_of_snow").asInt();  // Assuming default value 0
                double visKm = hourNode.path("vis_km").asDouble();
                double uv = hourNode.path("uv").asDouble();
                double precipMm = hourNode.path("precip_mm").asDouble();
                double snowCm = hourNode.path("snow_cm").asDouble();  // Assuming default value 0

                return new WeatherData(windKph, gustKph, pressureMb, humidity, cloud, chanceOfRain, chanceOfSnow, visKm, uv, precipMm, snowCm);

    }}
        return null;
    }

        public static void main(String[] args) throws IOException {
        LocalDateTime td = LocalDateTime.of(2024, 6, 18, 14, 0);

        WeatherData wd = getWeatherData(23.11, -45.56, td);
            System.out.println(wd.getGustKph());
    }
}


