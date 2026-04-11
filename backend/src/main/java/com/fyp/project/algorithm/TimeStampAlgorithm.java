package com.fyp.project.algorithm;

import com.fyp.project.model.Route;
import com.fyp.project.model.Waypoint;
import com.fyp.project.util.GeoUtils;

import java.time.LocalDateTime;
import java.time.temporal.ChronoUnit;
import java.util.List;

public class TimeStampAlgorithm {

    public static void setWaypointsTimestamps(Route route, List<Waypoint> explorationWP, double averageSpeedKmh) {
        LocalDateTime takeoffTime = route.getTakeoff_Time();
        double[] startCoordinates = route.getDept_airport_Lat_Lon();
        double[] endCoordinates = route.getDest_airport_Lat_Lon();

        double totalDistance = GeoUtils.haversineKM(
                startCoordinates[0], startCoordinates[1],
                endCoordinates[0], endCoordinates[1]);
        double totalTimeHours = totalDistance / averageSpeedKmh;
        long totalMinutes = Math.round(totalTimeHours * 60);

        for (Waypoint waypoint : explorationWP) {
            double distanceToWaypoint = GeoUtils.haversineKM(
                    startCoordinates[0], startCoordinates[1],
                    waypoint.getLatitude(), waypoint.getLongitude());

            double timeToWaypointMinutes = (distanceToWaypoint / totalDistance) * totalMinutes;

            LocalDateTime estimatedTime = takeoffTime.plus(Math.round(timeToWaypointMinutes), ChronoUnit.MINUTES);
            LocalDateTime roundedTime = roundToNearestHour(estimatedTime);

            waypoint.setTimestamp(roundedTime);
        }
    }

    private static LocalDateTime roundToNearestHour(LocalDateTime time) {
        int minutes = time.getMinute();
        if (minutes >= 30) {
            return time.truncatedTo(ChronoUnit.HOURS).plusHours(1);
        } else {
            return time.truncatedTo(ChronoUnit.HOURS);
        }
    }
}
