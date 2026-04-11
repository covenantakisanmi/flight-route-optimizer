package com.fyp.project.util;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class GeoUtilsTest {

    // KATL: 33.6367, -84.4281; KJFK: 40.6413, -73.7781
    private static final double KATL_LAT = 33.6367, KATL_LON = -84.4281;
    private static final double KJFK_LAT = 40.6413, KJFK_LON = -73.7781;

    @Test
    void haversineKM_KATL_to_KJFK() {
        double dist = GeoUtils.haversineKM(KATL_LAT, KATL_LON, KJFK_LAT, KJFK_LON);
        // Known distance ≈ 1,200 km
        assertTrue(dist > 1150 && dist < 1250, "KATL-KJFK should be ~1200 km, got " + dist);
    }

    @Test
    void haversineNM_KATL_to_KJFK() {
        double distNm = GeoUtils.haversineNM(KATL_LAT, KATL_LON, KJFK_LAT, KJFK_LON);
        // ~648 NM
        assertTrue(distNm > 620 && distNm < 680, "KATL-KJFK should be ~648 NM, got " + distNm);
    }

    @Test
    void haversine_zeroDistance() {
        assertEquals(0.0, GeoUtils.haversineKM(0, 0, 0, 0), 1e-6);
        assertEquals(0.0, GeoUtils.haversineNM(40.0, -74.0, 40.0, -74.0), 1e-6);
    }

    @Test
    void haversine_antipodal() {
        // North Pole to South Pole ≈ 20,015 km (half circumference)
        double dist = GeoUtils.haversineKM(90, 0, -90, 0);
        assertTrue(dist > 20000 && dist < 20100, "Pole-to-pole should be ~20015 km, got " + dist);
    }

    @Test
    void initialBearing_eastward() {
        // Same latitude, going east → bearing ≈ 90°
        double bearing = GeoUtils.initialBearing(0, 0, 0, 10);
        assertEquals(90.0, bearing, 0.5);
    }

    @Test
    void initialBearing_northward() {
        double bearing = GeoUtils.initialBearing(0, 0, 10, 0);
        assertEquals(0.0, bearing, 0.5);
    }

    @Test
    void crossTrackDistance_pointOnPath() {
        // Point exactly on the great circle should have ~0 cross-track distance
        double dist = GeoUtils.crossTrackDistanceKM(0, 0, 0, 90, 0, 45);
        assertEquals(0.0, dist, 1.0); // within 1 km tolerance
    }

    @Test
    void crossTrackDistance_pointOffPath() {
        // Path along equator, point at 1°N → ~111 km off
        double dist = GeoUtils.crossTrackDistanceKM(0, 0, 0, 90, 1, 45);
        assertTrue(dist > 100 && dist < 120, "1° off equator should be ~111 km, got " + dist);
    }

    @Test
    void destinationPoint_roundTrip() {
        // Go 100 km due east from origin, then back 100 km due west → should return near origin
        double[] dest = GeoUtils.destinationPoint(0, 0, 90, 100);
        double[] back = GeoUtils.destinationPoint(dest[0], dest[1], 270, 100);
        assertEquals(0.0, back[0], 0.01);
        assertEquals(0.0, back[1], 0.01);
    }

    @Test
    void destinationPoint_knownDistance() {
        double[] dest = GeoUtils.destinationPoint(0, 0, 0, 111.195); // ~1 degree north
        assertEquals(1.0, dest[0], 0.02);
        assertEquals(0.0, dest[1], 0.01);
    }
}
