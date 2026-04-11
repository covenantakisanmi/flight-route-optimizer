package com.fyp.project.algorithm;

import com.fyp.project.model.Route;
import com.fyp.project.model.Waypoint;
import com.fyp.project.util.GeoUtils;

import java.util.*;

public class AStarSearch {

    private static final double MIN_DISTANCE_NM = 10.0;
    private static final double MAX_DISTANCE_NM = 170.0;

    public static Route findOptimalRoute(List<Route> routes) {
        Route optimalRoute = null;
        double shortestDistance = Double.MAX_VALUE;

        for (Route route : routes) {
            Route shortestPathRoute = findShortestPathInRoute(route);
            double pathDistance = calculateTotalDistance(shortestPathRoute);

            if (pathDistance < shortestDistance) {
                shortestDistance = pathDistance;
                optimalRoute = shortestPathRoute;
            }
        }
        return optimalRoute;
    }

    private static Route findShortestPathInRoute(Route route) {
        double[] start = route.getDept_airport_Lat_Lon();
        double[] goal = route.getDest_airport_Lat_Lon();
        List<Waypoint> waypoints = route.getWaypoints();

        PriorityQueue<Node> openSet = new PriorityQueue<>(Comparator.comparingDouble(node -> node.f));
        Set<Waypoint> closedSet = new HashSet<>();
        Map<Waypoint, Waypoint> cameFrom = new HashMap<>();
        Map<Waypoint, Double> gScore = new HashMap<>();

        for (Waypoint waypoint : waypoints) {
            gScore.put(waypoint, Double.MAX_VALUE);
        }

        Waypoint startWaypoint = new Waypoint("start", start[1], start[0]);
        Waypoint goalWaypoint = new Waypoint("goal", goal[1], goal[0]);

        gScore.put(startWaypoint, 0.0);
        openSet.add(new Node(startWaypoint, 0.0, GeoUtils.haversineNM(start[0], start[1], goal[0], goal[1])));

        while (!openSet.isEmpty()) {
            Waypoint current = openSet.poll().waypoint;

            if (closedSet.contains(current)) continue;
            closedSet.add(current);

            // Goal check: close enough to destination (within MAX range)
            double distToGoal = GeoUtils.haversineNM(current.getLatitude(), current.getLongitude(), goal[0], goal[1]);
            if (distToGoal <= MAX_DISTANCE_NM && !current.equals(startWaypoint)) {
                return reconstructPath(cameFrom, current, goalWaypoint, startWaypoint);
            }

            for (Waypoint neighbor : getNeighbors(current, waypoints)) {
                if (closedSet.contains(neighbor)) continue;

                double tentativeGScore = gScore.get(current)
                        + GeoUtils.haversineNM(current.getLatitude(), current.getLongitude(), neighbor.getLatitude(), neighbor.getLongitude());

                if (tentativeGScore < gScore.getOrDefault(neighbor, Double.MAX_VALUE)) {
                    cameFrom.put(neighbor, current);
                    gScore.put(neighbor, tentativeGScore);
                    double fScore = tentativeGScore + GeoUtils.haversineNM(neighbor.getLatitude(), neighbor.getLongitude(), goal[0], goal[1]);
                    openSet.add(new Node(neighbor, tentativeGScore, fScore));
                }
            }
        }

        // No path found — return original route
        return route;
    }

    private static List<Waypoint> getNeighbors(Waypoint current, List<Waypoint> waypoints) {
        List<Waypoint> neighbors = new ArrayList<>();
        for (Waypoint waypoint : waypoints) {
            if (waypoint.equals(current)) continue;
            double distance = GeoUtils.haversineNM(current.getLatitude(), current.getLongitude(), waypoint.getLatitude(), waypoint.getLongitude());
            if (distance >= MIN_DISTANCE_NM && distance <= MAX_DISTANCE_NM) {
                neighbors.add(waypoint);
            }
        }
        return neighbors;
    }

    private static Route reconstructPath(Map<Waypoint, Waypoint> cameFrom, Waypoint current, Waypoint goal, Waypoint start) {
        List<Waypoint> totalPath = new ArrayList<>();

        while (cameFrom.containsKey(current)) {
            totalPath.add(0, current);
            current = cameFrom.get(current);
        }

        return new Route(totalPath, new double[]{start.getLatitude(), start.getLongitude()}, new double[]{goal.getLatitude(), goal.getLongitude()});
    }

    private static double calculateTotalDistance(Route route) {
        List<Waypoint> waypoints = route.getWaypoints();
        double totalDistance = 0.0;
        for (int i = 0; i < waypoints.size() - 1; i++) {
            totalDistance += GeoUtils.haversineNM(
                    waypoints.get(i).getLatitude(), waypoints.get(i).getLongitude(),
                    waypoints.get(i + 1).getLatitude(), waypoints.get(i + 1).getLongitude());
        }
        return totalDistance;
    }

    private static class Node {
        Waypoint waypoint;
        double g;
        double f;

        Node(Waypoint waypoint, double g, double f) {
            this.waypoint = waypoint;
            this.g = g;
            this.f = f;
        }
    }
}
