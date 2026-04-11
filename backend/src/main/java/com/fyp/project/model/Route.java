package com.fyp.project.model;

import com.fyp.project.util.GeoUtils;

import java.time.LocalDateTime;
import java.util.*;

public class Route {
    private List<Waypoint> waypoints;
    private String departure_airport;
    private String destination_airport;
    private double[] dest_airport_Lat_Lon;
    private double[] dept_airport_Lat_Lon;
    private double distance;
    private LocalDateTime takeoff_Time;

    public Route(List<Waypoint> waypoints, double[] departure, double[] destination) {
        this.waypoints = new ArrayList<>(waypoints);
        this.dept_airport_Lat_Lon = departure;
        this.dest_airport_Lat_Lon = destination;
        this.distance = calculateTotalDistance(waypoints);
    }

    public String getDeparture_airport() { return departure_airport; }
    public void setDeparture_airport(String departure_airport) { this.departure_airport = departure_airport; }

    public String getDestination_airport() { return destination_airport; }
    public void setDestination_airport(String destination_airport) { this.destination_airport = destination_airport; }

    public double[] getDept_airport_Lat_Lon() { return dept_airport_Lat_Lon; }
    public void setDept_airport_Lat_Lon(double[] dept_airport_Lat_Lon) { this.dept_airport_Lat_Lon = dept_airport_Lat_Lon; }

    public double[] getDest_airport_Lat_Lon() { return dest_airport_Lat_Lon; }
    public void setDest_airport_Lat_Lon(double[] dest_airport_Lat_Lon) { this.dest_airport_Lat_Lon = dest_airport_Lat_Lon; }

    public LocalDateTime getTakeoff_Time() { return takeoff_Time; }
    public void setTakeoff_Time(LocalDateTime takeoff_Time) { this.takeoff_Time = takeoff_Time; }

    public List<Waypoint> getWaypoints() { return waypoints; }
    public void setWaypoints(List<Waypoint> waypoints) { this.waypoints = waypoints; }

    public double getDistance() { return distance; }
    public void setDistance(double distance) { this.distance = distance; }

    private static double calculateTotalDistance(List<Waypoint> waypoints) {
        double totalDistance = 0.0;
        for (int i = 0; i < waypoints.size() - 1; i++) {
            totalDistance += GeoUtils.haversineNM(
                    waypoints.get(i).getLatitude(), waypoints.get(i).getLongitude(),
                    waypoints.get(i + 1).getLatitude(), waypoints.get(i + 1).getLongitude());
        }
        return totalDistance;
    }
}
