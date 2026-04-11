package com.fyp.project.algorithm;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class BoundaryCreationAlgorithmTest {

    @Test
    void boundary_containsStartAndEnd() {
        double[] start = {33.6367, -84.4281}; // KATL
        double[] end = {40.6413, -73.7781};   // KJFK
        double[][] waypoints = {
                {35.0, -80.0},
                {37.0, -78.0},
                {39.0, -76.0}
        };

        double[][] boundary = BoundaryCreationAlgorithm.constructRectangleBoundary(waypoints, 1, start, end);

        assertNotNull(boundary);
        assertEquals(4, boundary.length, "Boundary should have 4 corners");
        // First two corners are start and end
        assertArrayEquals(start, boundary[0], 0.001);
        assertArrayEquals(end, boundary[1], 0.001);
    }

    @Test
    void boundary_hasValidCoordinates() {
        double[] start = {0, 0};
        double[] end = {10, 10};
        double[][] waypoints = {
                {3, 3},
                {5, 5},
                {7, 7}
        };

        double[][] boundary = BoundaryCreationAlgorithm.constructRectangleBoundary(waypoints, 1, start, end);

        for (double[] corner : boundary) {
            assertTrue(corner[0] >= -90 && corner[0] <= 90, "Latitude out of range: " + corner[0]);
            assertTrue(corner[1] >= -180 && corner[1] <= 180, "Longitude out of range: " + corner[1]);
        }
    }

    @Test
    void findExtremePoint_returnsCorrectPoint() {
        double[] pointA = {0, 0};
        double[] pointB = {0, 10};
        // Points along equator — point at 2°N should be furthest from path
        double[][] waypoints = {
                {0.5, 5},
                {2.0, 5},
                {1.0, 5}
        };

        double[] extreme = BoundaryCreationAlgorithm.findExtremePoint(waypoints, pointA, pointB);
        assertNotNull(extreme);
        assertEquals(2.0, extreme[0], 0.001, "Point at 2°N should be the extreme point");
    }
}
