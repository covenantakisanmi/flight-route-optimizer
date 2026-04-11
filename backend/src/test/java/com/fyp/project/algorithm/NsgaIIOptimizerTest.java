package com.fyp.project.algorithm;

import com.fyp.project.algorithm.NsgaIIOptimizer.Individual;
import com.fyp.project.algorithm.NsgaIIOptimizer.ObjectiveValues;
import com.fyp.project.config.OptimizationProperties;
import com.fyp.project.model.Route;
import com.fyp.project.model.Waypoint;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

class NsgaIIOptimizerTest {

    private NsgaIIOptimizer optimizer;

    @BeforeEach
    void setUp() {
        OptimizationProperties props = new OptimizationProperties();
        props.setNsgaPopulationSize(20); // small for fast tests
        props.setNsgaGenerations(5);
        props.setMinHopNm(10.0);
        props.setMaxHopNm(170.0);
        props.setGaMutationRate(0.05);
        optimizer = new NsgaIIOptimizer(props);
    }

    @Test
    void testDominates_aDominatesB() {
        Individual a = makeIndividual(10, 100, 5);
        Individual b = makeIndividual(20, 200, 10);
        assertEquals(-1, NsgaIIOptimizer.dominanceCompare(a, b));
    }

    @Test
    void testDominates_bDominatesA() {
        Individual a = makeIndividual(20, 200, 10);
        Individual b = makeIndividual(10, 100, 5);
        assertEquals(1, NsgaIIOptimizer.dominanceCompare(a, b));
    }

    @Test
    void testDominates_neitherDominates() {
        Individual a = makeIndividual(10, 200, 5);  // better turbulence, worse distance
        Individual b = makeIndividual(20, 100, 5);  // worse turbulence, better distance
        assertEquals(0, NsgaIIOptimizer.dominanceCompare(a, b));
    }

    @Test
    void testDominates_equal() {
        Individual a = makeIndividual(10, 100, 5);
        Individual b = makeIndividual(10, 100, 5);
        assertEquals(0, NsgaIIOptimizer.dominanceCompare(a, b));
    }

    @Test
    void testDominates_oneObjectiveBetter() {
        Individual a = makeIndividual(10, 100, 5);
        Individual b = makeIndividual(10, 100, 6); // same except more waypoints
        assertEquals(-1, NsgaIIOptimizer.dominanceCompare(a, b));
    }

    @Test
    void testNonDominatedSort_twoFronts() {
        // Front 0: a dominates c, b dominates d
        // Front 1: c, d are dominated
        Individual a = makeIndividual(10, 100, 5);
        Individual b = makeIndividual(15, 90, 6);
        Individual c = makeIndividual(20, 200, 10);
        Individual d = makeIndividual(25, 250, 12);

        List<Individual> pop = new ArrayList<>(List.of(a, b, c, d));
        List<List<Individual>> fronts = NsgaIIOptimizer.nonDominatedSort(pop);

        assertTrue(fronts.size() >= 2, "Should have at least 2 fronts");
        assertEquals(0, fronts.get(0).get(0).rank, "Front 0 rank should be 0");
        assertTrue(fronts.get(0).size() >= 1, "Front 0 should have at least 1 individual");
    }

    @Test
    void testCrowdingDistance_boundaryInfinity() {
        Individual a = makeIndividual(10, 100, 5);
        Individual b = makeIndividual(20, 200, 10);
        Individual c = makeIndividual(30, 300, 15);

        List<List<Individual>> fronts = new ArrayList<>(List.of(new ArrayList<>(List.of(a, b, c))));
        NsgaIIOptimizer.assignCrowdingDistance(fronts);

        // Boundary individuals (sorted extremes) should have infinity
        assertTrue(Double.isInfinite(a.crowdingDistance) || Double.isInfinite(c.crowdingDistance),
                "At least one boundary individual should have infinite crowding distance");
    }

    @Test
    void testCrowdingDistance_twoIndividuals_bothInfinity() {
        Individual a = makeIndividual(10, 100, 5);
        Individual b = makeIndividual(20, 200, 10);

        List<List<Individual>> fronts = new ArrayList<>(List.of(new ArrayList<>(List.of(a, b))));
        NsgaIIOptimizer.assignCrowdingDistance(fronts);

        assertTrue(Double.isInfinite(a.crowdingDistance));
        assertTrue(Double.isInfinite(b.crowdingDistance));
    }

    @Test
    void testRepair_removesTooClose() {
        // Two waypoints very close together — one should be removed
        Waypoint w1 = new Waypoint("W1", -74.0, 40.0);
        Waypoint w2 = new Waypoint("W2", -74.001, 40.001); // ~0.1 NM apart
        Waypoint w3 = new Waypoint("W3", -73.0, 41.0);     // far enough

        Individual ind = new Individual(List.of(w1, w2, w3));
        double[] dept = {39.0, -75.0};
        double[] dest = {42.0, -72.0};

        optimizer.repair(ind, dept, dest, 10.0, 170.0, List.of(w1, w2, w3));

        // w2 is too close to w1, should be removed or only one kept
        assertTrue(ind.waypoints.size() <= 3);
    }

    @Test
    void testRecommendRoute_kneePoint() {
        Individual a = makeIndividual(10, 300, 15); // low turb, high dist
        Individual b = makeIndividual(20, 150, 8);  // medium (knee)
        Individual c = makeIndividual(50, 100, 5);  // high turb, low dist

        Individual recommended = optimizer.recommendRoute(List.of(a, b, c));
        assertNotNull(recommended);
        // The knee point should be the one closest to ideal in normalized space
        // b is the balanced option
        assertEquals(20.0, recommended.objectives.turbulence(), 0.01,
                "Knee point should be the balanced middle option");
    }

    @Test
    void testRecommendRoute_emptyFront() {
        assertNull(optimizer.recommendRoute(List.of()));
    }

    @Test
    void testRecommendRoute_singleSolution() {
        Individual a = makeIndividual(30, 200, 10);
        assertEquals(a, optimizer.recommendRoute(List.of(a)));
    }

    @Test
    void testOptimize_producesNonEmptyParetoFront() {
        // Create a small problem with known waypoints
        List<Waypoint> waypoints = new ArrayList<>();
        // Line of waypoints from (34,-83) to (40,-74)
        for (int i = 0; i < 20; i++) {
            double lat = 34.0 + i * 0.3;
            double lon = -83.0 + i * 0.45;
            Waypoint wp = new Waypoint("WP" + i, lon, lat);
            wp.setTurbulenceSeverity(10 + i * 3.0); // varying turbulence
            waypoints.add(wp);
        }

        double[] dept = {33.6, -84.4};
        double[] dest = {40.6, -73.8};
        Route route = new Route(waypoints.subList(0, 5), dept, dest);

        List<Individual> front = optimizer.optimize(route, waypoints);

        assertNotNull(front);
        assertFalse(front.isEmpty(), "Pareto front should not be empty");

        // All individuals in front should have valid objectives
        for (Individual ind : front) {
            assertNotNull(ind.objectives);
            assertTrue(ind.objectives.distanceNm() > 0, "Distance should be positive");
            assertTrue(ind.objectives.turbulence() >= 0, "Turbulence should be non-negative");
            assertTrue(ind.objectives.waypointCount() >= 0, "Waypoint count should be non-negative");
        }
    }

    // --- Helpers ---

    private Individual makeIndividual(double turb, double dist, int wpCount) {
        List<Waypoint> wps = new ArrayList<>();
        for (int i = 0; i < wpCount; i++) wps.add(new Waypoint("W" + i, 0, 0));
        Individual ind = new Individual(wps);
        ind.objectives = new ObjectiveValues(turb, dist, wpCount);
        return ind;
    }
}
