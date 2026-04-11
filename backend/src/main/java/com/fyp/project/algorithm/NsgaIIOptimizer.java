package com.fyp.project.algorithm;

import com.fyp.project.config.OptimizationProperties;
import com.fyp.project.model.Route;
import com.fyp.project.model.Waypoint;
import com.fyp.project.util.GeoUtils;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Component;

import java.util.*;
import java.util.concurrent.ThreadLocalRandom;

/**
 * NSGA-II multi-objective optimizer for flight routes.
 * Optimizes three objectives simultaneously:
 *   1. Minimize average turbulence score
 *   2. Minimize total distance (NM)
 *   3. Minimize waypoint count
 *
 * Returns a Pareto frontier of non-dominated solutions.
 */
@Component
public class NsgaIIOptimizer {

    private static final Logger log = LoggerFactory.getLogger(NsgaIIOptimizer.class);

    private final OptimizationProperties props;

    public NsgaIIOptimizer(OptimizationProperties props) {
        this.props = props;
    }

    public int getPopulationSize() { return props.getNsgaPopulationSize(); }
    public int getGenerations() { return props.getNsgaGenerations(); }

    // --- Data types ---

    public record ObjectiveValues(double turbulence, double distanceNm, int waypointCount) {}

    public static class Individual {
        public List<Waypoint> waypoints;
        public ObjectiveValues objectives;
        int rank;
        double crowdingDistance;

        Individual(List<Waypoint> waypoints) {
            this.waypoints = new ArrayList<>(waypoints);
        }

        Individual copy() {
            Individual c = new Individual(this.waypoints);
            c.objectives = this.objectives;
            c.rank = this.rank;
            c.crowdingDistance = this.crowdingDistance;
            return c;
        }
    }

    // --- Main entry point ---

    public List<Individual> optimize(Route initialRoute, List<Waypoint> scoredWaypoints) {
        return optimize(initialRoute, scoredWaypoints, null);
    }

    public List<Individual> optimize(Route initialRoute, List<Waypoint> scoredWaypoints,
                                     java.util.function.Consumer<com.fyp.project.dto.ProgressEvent> progressCallback) {
        int popSize = props.getNsgaPopulationSize();
        int generations = props.getNsgaGenerations();
        double minHop = props.getMinHopNm();
        double maxHop = props.getMaxHopNm();

        double[] dept = initialRoute.getDept_airport_Lat_Lon();
        double[] dest = initialRoute.getDest_airport_Lat_Lon();

        log.info("NSGA-II starting: pop={}, gen={}, waypoints={}", popSize, generations, scoredWaypoints.size());

        // Initialize population
        List<Individual> population = new ArrayList<>();

        // 10% seeded from A* (mutated variants of initial route)
        int seeded = popSize / 10;
        for (int i = 0; i < seeded; i++) {
            List<Waypoint> mutated = mutateWaypoints(initialRoute.getWaypoints(), scoredWaypoints, dept, dest, minHop, maxHop);
            population.add(new Individual(mutated));
        }

        // 90% random corridor walks
        for (int i = seeded; i < popSize; i++) {
            List<Waypoint> random = generateRandomRoute(dept, dest, scoredWaypoints, minHop, maxHop);
            population.add(new Individual(random));
        }

        // Evaluate initial population
        evaluateAll(population, dept, dest);

        // Main loop
        for (int gen = 0; gen < generations; gen++) {
            if (progressCallback != null) {
                progressCallback.accept(new com.fyp.project.dto.ProgressEvent(
                        "OPTIMIZING", "Running NSGA-II evolution...", gen + 1, generations));
            }
            // Create offspring
            List<Individual> offspring = new ArrayList<>();
            while (offspring.size() < popSize) {
                Individual p1 = tournamentSelect(population);
                Individual p2 = tournamentSelect(population);
                Individual child = crossover(p1, p2, dept, dest);
                mutate(child, scoredWaypoints, dept, dest, minHop, maxHop);
                repair(child, dept, dest, minHop, maxHop, scoredWaypoints);
                offspring.add(child);
            }

            evaluateAll(offspring, dept, dest);

            // Combine parent + offspring
            List<Individual> combined = new ArrayList<>(population);
            combined.addAll(offspring);

            // Non-dominated sort + crowding
            List<List<Individual>> fronts = nonDominatedSort(combined);
            assignCrowdingDistance(fronts);

            // Select next generation
            population = new ArrayList<>();
            for (List<Individual> front : fronts) {
                if (population.size() + front.size() <= popSize) {
                    population.addAll(front);
                } else {
                    front.sort((a, b) -> Double.compare(b.crowdingDistance, a.crowdingDistance));
                    int remaining = popSize - population.size();
                    population.addAll(front.subList(0, remaining));
                    break;
                }
            }
        }

        // Final sort
        List<List<Individual>> finalFronts = nonDominatedSort(population);
        assignCrowdingDistance(finalFronts);

        List<Individual> paretoFront = finalFronts.isEmpty() ? List.of() : finalFronts.get(0);
        log.info("NSGA-II complete: Pareto front size = {}", paretoFront.size());
        return paretoFront;
    }

    /**
     * Select the recommended route — the "knee point" closest to the ideal in normalized space.
     */
    public Individual recommendRoute(List<Individual> paretoFront) {
        if (paretoFront.isEmpty()) return null;
        if (paretoFront.size() == 1) return paretoFront.get(0);

        // Find ideal (min of each objective) and nadir (max)
        double minTurb = Double.MAX_VALUE, maxTurb = -Double.MAX_VALUE;
        double minDist = Double.MAX_VALUE, maxDist = -Double.MAX_VALUE;
        double minWp = Double.MAX_VALUE, maxWp = -Double.MAX_VALUE;

        for (Individual ind : paretoFront) {
            ObjectiveValues o = ind.objectives;
            minTurb = Math.min(minTurb, o.turbulence());
            maxTurb = Math.max(maxTurb, o.turbulence());
            minDist = Math.min(minDist, o.distanceNm());
            maxDist = Math.max(maxDist, o.distanceNm());
            minWp = Math.min(minWp, o.waypointCount());
            maxWp = Math.max(maxWp, o.waypointCount());
        }

        double rangeTurb = maxTurb - minTurb;
        double rangeDist = maxDist - minDist;
        double rangeWp = maxWp - minWp;

        Individual best = null;
        double bestDist2 = Double.MAX_VALUE;

        for (Individual ind : paretoFront) {
            ObjectiveValues o = ind.objectives;
            double nt = rangeTurb > 0 ? (o.turbulence() - minTurb) / rangeTurb : 0;
            double nd = rangeDist > 0 ? (o.distanceNm() - minDist) / rangeDist : 0;
            double nw = rangeWp > 0 ? (o.waypointCount() - minWp) / rangeWp : 0;
            double d2 = nt * nt + nd * nd + nw * nw;
            if (d2 < bestDist2) {
                bestDist2 = d2;
                best = ind;
            }
        }
        return best;
    }

    // --- Non-dominated sorting ---

    static List<List<Individual>> nonDominatedSort(List<Individual> population) {
        int n = population.size();
        int[] dominationCount = new int[n];
        List<List<Integer>> dominatedBy = new ArrayList<>();
        for (int i = 0; i < n; i++) dominatedBy.add(new ArrayList<>());

        List<Integer> firstFront = new ArrayList<>();

        for (int i = 0; i < n; i++) {
            for (int j = i + 1; j < n; j++) {
                int cmp = dominanceCompare(population.get(i), population.get(j));
                if (cmp < 0) { // i dominates j
                    dominatedBy.get(i).add(j);
                    dominationCount[j]++;
                } else if (cmp > 0) { // j dominates i
                    dominatedBy.get(j).add(i);
                    dominationCount[i]++;
                }
            }
            if (dominationCount[i] == 0) {
                population.get(i).rank = 0;
                firstFront.add(i);
            }
        }

        List<List<Individual>> fronts = new ArrayList<>();
        List<Integer> currentFront = firstFront;
        int rank = 0;

        while (!currentFront.isEmpty()) {
            List<Individual> front = new ArrayList<>();
            List<Integer> nextFront = new ArrayList<>();
            for (int idx : currentFront) {
                Individual ind = population.get(idx);
                ind.rank = rank;
                front.add(ind);
                for (int dominated : dominatedBy.get(idx)) {
                    dominationCount[dominated]--;
                    if (dominationCount[dominated] == 0) {
                        population.get(dominated).rank = rank + 1;
                        nextFront.add(dominated);
                    }
                }
            }
            fronts.add(front);
            currentFront = nextFront;
            rank++;
        }

        return fronts;
    }

    /**
     * Returns -1 if a dominates b, +1 if b dominates a, 0 if neither.
     */
    static int dominanceCompare(Individual a, Individual b) {
        ObjectiveValues oa = a.objectives;
        ObjectiveValues ob = b.objectives;

        boolean aBetter = false, bBetter = false;

        if (oa.turbulence() < ob.turbulence()) aBetter = true;
        else if (oa.turbulence() > ob.turbulence()) bBetter = true;

        if (oa.distanceNm() < ob.distanceNm()) aBetter = true;
        else if (oa.distanceNm() > ob.distanceNm()) bBetter = true;

        if (oa.waypointCount() < ob.waypointCount()) aBetter = true;
        else if (oa.waypointCount() > ob.waypointCount()) bBetter = true;

        if (aBetter && !bBetter) return -1;
        if (bBetter && !aBetter) return 1;
        return 0;
    }

    // --- Crowding distance ---

    static void assignCrowdingDistance(List<List<Individual>> fronts) {
        for (List<Individual> front : fronts) {
            for (Individual ind : front) ind.crowdingDistance = 0;
            if (front.size() <= 2) {
                for (Individual ind : front) ind.crowdingDistance = Double.POSITIVE_INFINITY;
                continue;
            }

            // For each objective
            crowdByObjective(front, ind2 -> ind2.objectives.turbulence());
            crowdByObjective(front, ind2 -> ind2.objectives.distanceNm());
            crowdByObjective(front, ind2 -> (double) ind2.objectives.waypointCount());
        }
    }

    private static void crowdByObjective(List<Individual> front, java.util.function.ToDoubleFunction<Individual> extractor) {
        front.sort(Comparator.comparingDouble(extractor));
        double minVal = extractor.applyAsDouble(front.get(0));
        double maxVal = extractor.applyAsDouble(front.get(front.size() - 1));
        double range = maxVal - minVal;

        front.get(0).crowdingDistance = Double.POSITIVE_INFINITY;
        front.get(front.size() - 1).crowdingDistance = Double.POSITIVE_INFINITY;

        if (range > 0) {
            for (int i = 1; i < front.size() - 1; i++) {
                double gap = extractor.applyAsDouble(front.get(i + 1)) - extractor.applyAsDouble(front.get(i - 1));
                front.get(i).crowdingDistance += gap / range;
            }
        }
    }

    // --- Genetic operators ---

    private Individual tournamentSelect(List<Individual> population) {
        ThreadLocalRandom rng = ThreadLocalRandom.current();
        Individual best = population.get(rng.nextInt(population.size()));
        Individual challenger = population.get(rng.nextInt(population.size()));
        // Prefer lower rank, then higher crowding distance
        if (challenger.rank < best.rank ||
                (challenger.rank == best.rank && challenger.crowdingDistance > best.crowdingDistance)) {
            best = challenger;
        }
        return best.copy();
    }

    private Individual crossover(Individual p1, Individual p2, double[] dept, double[] dest) {
        List<Waypoint> child = new ArrayList<>();
        Set<String> seen = new LinkedHashSet<>();

        int cut = Math.min(p1.waypoints.size(), p2.waypoints.size()) / 2;

        // First half from p1
        for (int i = 0; i < Math.min(cut, p1.waypoints.size()); i++) {
            Waypoint wp = p1.waypoints.get(i);
            if (seen.add(wp.getId())) child.add(wp);
        }
        // Second half from p2
        for (int i = cut; i < p2.waypoints.size(); i++) {
            Waypoint wp = p2.waypoints.get(i);
            if (seen.add(wp.getId())) child.add(wp);
        }

        return new Individual(child);
    }

    private void mutate(Individual ind, List<Waypoint> allWaypoints, double[] dept, double[] dest, double minHop, double maxHop) {
        ThreadLocalRandom rng = ThreadLocalRandom.current();
        double mutationRate = props.getGaMutationRate();

        for (int i = 0; i < ind.waypoints.size(); i++) {
            if (rng.nextDouble() < mutationRate) {
                if (rng.nextDouble() < 0.9) {
                    // Replace waypoint
                    Waypoint current = ind.waypoints.get(i);
                    Waypoint replacement = findNearbyWaypoint(current, allWaypoints, maxHop);
                    if (replacement != null) {
                        ind.waypoints.set(i, replacement);
                    }
                } else {
                    // Insert or delete
                    if (ind.waypoints.size() > 2 && rng.nextBoolean()) {
                        ind.waypoints.remove(i);
                        i--;
                    } else if (!allWaypoints.isEmpty()) {
                        Waypoint insert = allWaypoints.get(rng.nextInt(allWaypoints.size()));
                        ind.waypoints.add(i, insert);
                    }
                }
            }
        }
    }

    void repair(Individual ind, double[] dept, double[] dest, double minHop, double maxHop, List<Waypoint> allWaypoints) {
        // Remove waypoints that are too close together
        List<Waypoint> repaired = new ArrayList<>();
        double[] prev = dept;

        for (Waypoint wp : ind.waypoints) {
            double dist = GeoUtils.haversineNM(prev[0], prev[1], wp.getLatitude(), wp.getLongitude());
            if (dist >= minHop) {
                repaired.add(wp);
                prev = new double[]{wp.getLatitude(), wp.getLongitude()};
            }
        }

        // Insert waypoints when gap > maxHop
        List<Waypoint> filled = new ArrayList<>();
        prev = dept;
        for (Waypoint wp : repaired) {
            double dist = GeoUtils.haversineNM(prev[0], prev[1], wp.getLatitude(), wp.getLongitude());
            if (dist > maxHop) {
                // Find a waypoint to insert in the gap
                double midLat = (prev[0] + wp.getLatitude()) / 2;
                double midLon = (prev[1] + wp.getLongitude()) / 2;
                Waypoint fill = findClosestWaypoint(midLat, midLon, allWaypoints);
                if (fill != null) filled.add(fill);
            }
            filled.add(wp);
            prev = new double[]{wp.getLatitude(), wp.getLongitude()};
        }

        ind.waypoints = filled;
    }

    private List<Waypoint> generateRandomRoute(double[] dept, double[] dest, List<Waypoint> allWaypoints, double minHop, double maxHop) {
        List<Waypoint> route = new ArrayList<>();
        double[] current = dept.clone();
        Set<String> used = new HashSet<>();
        int maxSteps = 50;

        for (int step = 0; step < maxSteps; step++) {
            double distToGoal = GeoUtils.haversineNM(current[0], current[1], dest[0], dest[1]);
            if (distToGoal <= maxHop) break;

            List<Waypoint> candidates = new ArrayList<>();
            for (Waypoint wp : allWaypoints) {
                if (used.contains(wp.getId())) continue;
                double dist = GeoUtils.haversineNM(current[0], current[1], wp.getLatitude(), wp.getLongitude());
                double distWpToGoal = GeoUtils.haversineNM(wp.getLatitude(), wp.getLongitude(), dest[0], dest[1]);
                if (dist >= minHop && dist <= maxHop && distWpToGoal < distToGoal) {
                    candidates.add(wp);
                }
            }
            if (candidates.isEmpty()) break;

            Waypoint next = candidates.get(ThreadLocalRandom.current().nextInt(candidates.size()));
            route.add(next);
            used.add(next.getId());
            current = new double[]{next.getLatitude(), next.getLongitude()};
        }

        return route;
    }

    private List<Waypoint> mutateWaypoints(List<Waypoint> original, List<Waypoint> all, double[] dept, double[] dest, double minHop, double maxHop) {
        List<Waypoint> mutated = new ArrayList<>(original);
        ThreadLocalRandom rng = ThreadLocalRandom.current();
        for (int i = 0; i < mutated.size(); i++) {
            if (rng.nextDouble() < 0.3) {
                Waypoint replacement = findNearbyWaypoint(mutated.get(i), all, maxHop);
                if (replacement != null) mutated.set(i, replacement);
            }
        }
        return mutated;
    }

    // --- Evaluation ---

    private void evaluateAll(List<Individual> population, double[] dept, double[] dest) {
        for (Individual ind : population) {
            ind.objectives = evaluate(ind, dept, dest);
        }
    }

    private ObjectiveValues evaluate(Individual ind, double[] dept, double[] dest) {
        List<Waypoint> wps = ind.waypoints;
        if (wps.isEmpty()) {
            double directDist = GeoUtils.haversineNM(dept[0], dept[1], dest[0], dest[1]);
            return new ObjectiveValues(50.0, directDist, 0);
        }

        // Average turbulence
        double totalTurb = 0;
        for (Waypoint wp : wps) totalTurb += wp.getTurbulenceSeverity();
        double avgTurb = totalTurb / wps.size();

        // Total distance
        double totalDist = GeoUtils.haversineNM(dept[0], dept[1], wps.get(0).getLatitude(), wps.get(0).getLongitude());
        for (int i = 0; i < wps.size() - 1; i++) {
            totalDist += GeoUtils.haversineNM(wps.get(i).getLatitude(), wps.get(i).getLongitude(),
                    wps.get(i + 1).getLatitude(), wps.get(i + 1).getLongitude());
        }
        totalDist += GeoUtils.haversineNM(wps.get(wps.size() - 1).getLatitude(), wps.get(wps.size() - 1).getLongitude(),
                dest[0], dest[1]);

        return new ObjectiveValues(avgTurb, totalDist, wps.size());
    }

    // --- Helpers ---

    private Waypoint findNearbyWaypoint(Waypoint center, List<Waypoint> all, double maxDist) {
        List<Waypoint> nearby = new ArrayList<>();
        for (Waypoint wp : all) {
            double dist = GeoUtils.haversineNM(center.getLatitude(), center.getLongitude(), wp.getLatitude(), wp.getLongitude());
            if (dist > 0 && dist <= maxDist && !wp.getId().equals(center.getId())) {
                nearby.add(wp);
            }
        }
        if (nearby.isEmpty()) return null;
        return nearby.get(ThreadLocalRandom.current().nextInt(nearby.size()));
    }

    private Waypoint findClosestWaypoint(double lat, double lon, List<Waypoint> all) {
        Waypoint closest = null;
        double minDist = Double.MAX_VALUE;
        for (Waypoint wp : all) {
            double dist = GeoUtils.haversineNM(lat, lon, wp.getLatitude(), wp.getLongitude());
            if (dist < minDist) {
                minDist = dist;
                closest = wp;
            }
        }
        return closest;
    }
}
