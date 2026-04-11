package com.fyp.project.service;

import com.fyp.project.model.Waypoint;
import com.fyp.project.model.WeatherData;
import com.fyp.project.algorithm.TurbulencePrediction;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;

import java.io.IOException;

@Service
public class WaypointService {

    @Autowired
    private WeatherService weatherService;

    public WeatherData getWeather_of_waypoint(Waypoint waypoint) throws IOException {
        WeatherData wd;
        wd = weatherService.getWeatherData(waypoint.getLatitude(), waypoint.getLongitude(), waypoint.getTimestamp());
        return wd;
    }

    public void calculateTurbulence(Waypoint waypoint) throws IOException {
        WeatherData weatherD = getWeather_of_waypoint(waypoint);
        System.out.println("weather of " +waypoint.getId()+"  gotten and time stamp is   "+waypoint.getTimestamp());
        double prediction = TurbulencePrediction.predictTurbulencePercentage(weatherD);
        waypoint.setTurbulenceSeverity(prediction);
    }
}
