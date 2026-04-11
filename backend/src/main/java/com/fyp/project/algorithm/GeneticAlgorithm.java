package com.fyp.project.algorithm;

import com.fyp.project.model.Route;
import com.fyp.project.model.Waypoint;
import com.fyp.project.util.GeoUtils;

import java.util.*;
import java.util.concurrent.ThreadLocalRandom;

@Deprecated(since = "2.0", forRemoval = false)
public class GeneticAlgorithm {

    private static final int POPULATION_SIZE = 200;
    private static final int GENERATIONS = 20;
    private static final double MUTATION_RATE = 0.05;
    private static final double MIN_DISTANCE_NM = 10.0;
    private static final double MAX_DISTANCE_NM = 170.0;
    private static final int TOURNAMENT_SIZE = 5;

    public static List<Route> optimizeRoutes(Route initialRoute, List<Waypoint> waypoints, int topN) {
        List<Route> population = initializePopulation(initialRoute, waypoints);

        for (int generation = 0; generation < GENERATIONS; generation++) {
            population = evolvePopulation(population, waypoints);
        }

        population.sort(Comparator.comparingDouble(GeneticAlgorithm::calculateFitness));
        return population.subList(0, Math.min(topN, population.size()));
    }

    private static List<Route> initializePopulation(Route initialRoute, List<Waypoint> waypoints) {
        List<Route> population = new ArrayList<>();
        for (int i = 0; i < POPULATION_SIZE; i++) {
            population.add(generateRandomRoute(initialRoute, waypoints));
        }
        return population;
    }

    private static Route generateRandomRoute(Route initialRoute, List<Waypoint> allWaypoints) {
        // Work on a copy so we don't modify the original list
        List<Waypoint> available = new ArrayList<>(allWaypoints);
        List<Waypoint> routeWaypointsFromStart = new ArrayList<>();
        List<Waypoint> routeWaypointsFromEnd = new ArrayList<>();
        double[] currentCoordStart = initialRoute.getDept_airport_Lat_Lon();
        double[] currentCoordEnd = initialRoute.getDest_airport_Lat_Lon();

        boolean fromStart = true;
        boolean converged = false;

        while (!converged) {
            if (fromStart) {
                Waypoint next = selectRandomWaypointCloser(currentCoordStart, currentCoordEnd, available, MIN_DISTANCE_NM, MAX_DISTANCE_NM);
                if (next == null) break;
                available.remove(next);
                routeWaypointsFromStart.add(next);
                currentCoordStart = new double[]{next.getLatitude(), next.getLongitude()};
                fromStart = false;
            } else {
                Waypoint next = selectRandomWaypointCloser(currentCoordEnd, currentCoordStart, available, MIN_DISTANCE_NM, MAX_DISTANCE_NM);
                if (next == null) break;
                available.remove(next);
                routeWaypointsFromEnd.add(0, next);
                currentCoordEnd = new double[]{next.getLatitude(), next.getLongitude()};
                fromStart = true;
            }

            double distanceToConverge = GeoUtils.haversineNM(currentCoordStart[0], currentCoordStart[1], currentCoordEnd[0], currentCoordEnd[1]);
            if (distanceToConverge <= MAX_DISTANCE_NM) {
                converged = true;
            }
        }

        List<Waypoint> routeWaypoints = new ArrayList<>();
        routeWaypoints.addAll(routeWaypointsFromStart);
        routeWaypoints.addAll(routeWaypointsFromEnd);

        return new Route(routeWaypoints, initialRoute.getDept_airport_Lat_Lon(), initialRoute.getDest_airport_Lat_Lon());
    }

    private static Waypoint selectRandomWaypointCloser(double[] currentCoord, double[] targetCoord, List<Waypoint> waypoints, double minDist, double maxDist) {
        List<Waypoint> candidates = new ArrayList<>();
        double currentToTarget = GeoUtils.haversineNM(currentCoord[0], currentCoord[1], targetCoord[0], targetCoord[1]);

        for (Waypoint wp : waypoints) {
            double dist = GeoUtils.haversineNM(currentCoord[0], currentCoord[1], wp.getLatitude(), wp.getLongitude());
            double distToTarget = GeoUtils.haversineNM(wp.getLatitude(), wp.getLongitude(), targetCoord[0], targetCoord[1]);

            if (dist >= minDist && dist <= maxDist && distToTarget < currentToTarget) {
                candidates.add(wp);
            }
        }
        if (candidates.isEmpty()) {
            return null;
        }
        return candidates.get(ThreadLocalRandom.current().nextInt(candidates.size()));
    }

    static double calculateFitness(Route route) {
        List<Waypoint> wps = route.getWaypoints();
        if (wps.isEmpty()) return Double.MAX_VALUE;

        double averageTurbulence = wps.stream()
                .mapToDouble(Waypoint::getTurbulenceSeverity)
                .average()
                .orElse(Double.MAX_VALUE);

        double maxTurbulence = wps.stream()
                .mapToDouble(Waypoint::getTurbulenceSeverity)
                .max()
                .orElse(Double.MAX_VALUE);

        // Compute total route distance and penalize excessive detours
        double[] dept = route.getDept_airport_Lat_Lon();
        double[] dest = route.getDest_airport_Lat_Lon();
        if (dept != null && dest != null) {
            double[] prev = dept;
            double totalDist = 0;
            for (Waypoint wp : wps) {
                totalDist += GeoUtils.haversineNM(prev[0], prev[1], wp.getLatitude(), wp.getLongitude());
                prev = new double[]{wp.getLatitude(), wp.getLongitude()};
            }
            totalDist += GeoUtils.haversineNM(prev[0], prev[1], dest[0], dest[1]);

            double directDist = GeoUtils.haversineNM(dept[0], dept[1], dest[0], dest[1]);
            if (directDist > 0) {
                double detourRatio = totalDist / directDist;
                // Penalize routes that exceed 110% of the great-circle distance
                double distancePenalty = Math.max(0, (detourRatio - 1.1)) * 50.0;
                return averageTurbulence + maxTurbulence * 0.1 + distancePenalty;
            }
        }

        return averageTurbulence + maxTurbulence * 0.1;
    }

    private static List<Route> evolvePopulation(List<Route> population, List<Waypoint> waypoints) {
        List<Route> newPopulation = new ArrayList<>();

        // Elitism: keep top 10% unchanged
        population.sort(Comparator.comparingDouble(GeneticAlgorithm::calculateFitness));
        int eliteCount = Math.max(1, population.size() / 10);
        for (int i = 0; i < eliteCount; i++) {
            newPopulation.add(population.get(i));
        }

        // Fill rest with children
        for (int i = eliteCount; i < population.size(); i++) {
            Route parent1 = tournamentSelect(population);
            Route parent2 = tournamentSelect(population);
            Route child = crossover(parent1, parent2);
            mutate(child, waypoints);
            newPopulation.add(child);
        }
        return newPopulation;
    }

    private static Route tournamentSelect(List<Route> population) {
        Route best = null;
        double bestFitness = Double.MAX_VALUE;
        for (int i = 0; i < TOURNAMENT_SIZE; i++) {
            Route candidate = population.get(ThreadLocalRandom.current().nextInt(population.size()));
            double fitness = calculateFitness(candidate);
            if (fitness < bestFitness) {
                bestFitness = fitness;
                best = candidate;
            }
        }
        return best;
    }

    private static Route crossover(Route parent1, Route parent2) {
        List<Waypoint> childWaypoints = new ArrayList<>();
        Set<String> seen = new HashSet<>();

        int size1 = parent1.getWaypoints().size();
        int size2 = parent2.getWaypoints().size();
        int minSize = Math.min(size1, size2);

        // Take first half from parent1, second half from parent2, avoiding duplicates
        for (int i = 0; i < minSize; i++) {
            Waypoint wp;
            if (i < minSize / 2) {
                wp = parent1.getWaypoints().get(i);
            } else {
                wp = parent2.getWaypoints().get(i);
            }
            if (seen.add(wp.getId())) {
                childWaypoints.add(wp);
            }
        }

        // Append remaining from the longer parent
        List<Waypoint> longer = size1 > size2 ? parent1.getWaypoints() : parent2.getWaypoints();
        for (int i = minSize; i < longer.size(); i++) {
            Waypoint wp = longer.get(i);
            if (seen.add(wp.getId())) {
                childWaypoints.add(wp);
            }
        }

        return new Route(childWaypoints, parent1.getDept_airport_Lat_Lon(), parent1.getDest_airport_Lat_Lon());
    }

    private static void mutate(Route route, List<Waypoint> waypoints) {
        for (int i = 0; i < route.getWaypoints().size(); i++) {
            if (ThreadLocalRandom.current().nextDouble() < MUTATION_RATE) {
                Waypoint wp = route.getWaypoints().get(i);
                Waypoint newWp = selectRandomWaypointCloser(
                        new double[]{wp.getLatitude(), wp.getLongitude()},
                        route.getDest_airport_Lat_Lon(), waypoints, MIN_DISTANCE_NM, MAX_DISTANCE_NM);
                if (newWp != null) {
                    route.getWaypoints().set(i, newWp);
                }
            }
        }
    }
}
