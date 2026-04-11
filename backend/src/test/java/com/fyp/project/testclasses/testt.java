package com.fyp.project.testclasses;

import com.fyp.project.model.WeatherData;
import org.json.JSONArray;
import org.json.JSONObject;

import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.net.HttpURLConnection;
import java.net.URL;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import org.json.JSONException;

public class testt {

    // Replace with your actual API key and URL
    private static final String API_KEY = "b0a7a738d6ce4808a04152051240706 ";
    private static final String API_URL = "https://api.weatherapi.com/v1/forecast.json";

    // Method to fetch weather data based on waypoint information
    public static WeatherData fetchWeatherData(double latitude, double longitude, LocalDateTime dateTime) throws IOException, JSONException {
        String apiUrl = buildApiUrl(latitude, longitude);
        String apiResponse = sendHttpRequest(apiUrl);

        // Parse JSON response and extract relevant weather data
        JSONObject jsonResponse = new JSONObject(apiResponse);
        JSONObject location = jsonResponse.getJSONObject("location");
        JSONObject forecast = jsonResponse.getJSONObject("forecast");

        // Find the closest hourly forecast to the given dateTime
        JSONArray forecastDays = forecast.getJSONArray("forecastday");
        JSONObject closestForecast = findClosestForecast(forecastDays, dateTime);

        // Extract current weather data from the closest forecast
        JSONObject currentData = closestForecast.getJSONObject("hour").getJSONObject(String.valueOf(0));

        double windKph = currentData.getDouble("wind_kph");
        double gustKph = currentData.getDouble("gust_kph");
        double pressureMb = currentData.getDouble("pressure_mb");
        int humidity = currentData.getInt("humidity");
        int cloud = currentData.getInt("cloud");
        double precipMm = currentData.getDouble("precip_mm");
        double snowCm = currentData.getDouble("snow_cm");
        double visKm = currentData.getDouble("vis_km");
        double uv = currentData.getDouble("uv");

        return new WeatherData(windKph, gustKph, pressureMb, humidity, cloud, 0, 0, visKm, uv, precipMm, snowCm);
    }

    public static void main(String[] args) throws IOException, JSONException {
            LocalDateTime td = LocalDateTime.of(2024, 6, 19, 14, 30);

            WeatherData wd = testt.fetchWeatherData(23.11, -45.56, td);

            System.out.println(wd.getChanceOfRain());

        }

    // Method to build the API URL based on coordinates
    private static String buildApiUrl(double latitude, double longitude) {
        return String.format("%s?key=%s&q=%.4f,%.4f&days=1&aqi=no&alerts=no", API_URL, API_KEY, latitude, longitude);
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

    // Method to find the closest hourly forecast to the given dateTime
    private static JSONObject findClosestForecast(JSONArray forecastDays, LocalDateTime dateTime) throws JSONException {
        LocalDateTime closestDateTime = LocalDateTime.MAX;
        JSONObject closestForecast = null;

        for (int i = 0; i < forecastDays.length(); i++) {
            JSONObject forecastDay = forecastDays.getJSONObject(i);
            JSONArray hours = forecastDay.getJSONArray("hour");

            for (int j = 0; j < hours.length(); j++) {
                JSONObject hourData = hours.getJSONObject(j);
                LocalDateTime forecastDateTime = LocalDateTime.parse(hourData.getString("time"), DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm"));

                if (Math.abs(forecastDateTime.atZone(ZoneId.systemDefault()).toEpochSecond() - dateTime.atZone(ZoneId.systemDefault()).toEpochSecond()) <
                        Math.abs(closestDateTime.atZone(ZoneId.systemDefault()).toEpochSecond() - dateTime.atZone(ZoneId.systemDefault()).toEpochSecond())) {
                    closestDateTime = forecastDateTime;
                    closestForecast = forecastDay;
                }
            }
        }

        return closestForecast;
    }
}

