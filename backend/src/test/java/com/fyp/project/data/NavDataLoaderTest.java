package com.fyp.project.data;

import com.fyp.project.model.Waypoint;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;

class NavDataLoaderTest {

    private NavDataLoader loader;

    @BeforeEach
    void setUp() {
        loader = new NavDataLoader();
        loader.init();
    }

    @Test
    void testLoadFixes_parsesFixtureFile() {
        // The test fixture has 18 valid entries (20 lines - header/version/EOF/zero-coord)
        assertTrue(loader.getFixCount() > 0, "Should load at least some fixes");
    }

    @Test
    void testLoadFixes_skipsHeaderAndEOF() {
        // Verify that header line 'I', version line, and '99' EOF marker are not loaded as fixes
        List<Waypoint> iResults = loader.findByIdent("I");
        assertTrue(iResults.isEmpty(), "'I' header should not be loaded as a fix");

        List<Waypoint> eofResults = loader.findByIdent("99");
        assertTrue(eofResults.isEmpty(), "'99' EOF marker should not be loaded as a fix");
    }

    @Test
    void testLoadFixes_skipsZeroCoordinates() {
        // 0000E is at 0,0 and should be skipped
        List<Waypoint> results = loader.findByIdent("0000E");
        assertTrue(results.isEmpty(), "Zero-coordinate entries should be skipped");
    }

    @Test
    void testFindByIdent_returnsKnownFix() {
        List<Waypoint> results = loader.findByIdent("SHINE");
        assertFalse(results.isEmpty(), "SHINE should be found");
        Waypoint shine = results.get(0);
        assertEquals(34.0, shine.getLatitude(), 0.01);
        assertEquals(-83.5, shine.getLongitude(), 0.01);
    }

    @Test
    void testFindByIdent_caseInsensitive() {
        List<Waypoint> results = loader.findByIdent("shine");
        assertFalse(results.isEmpty(), "Case-insensitive search should work");
    }

    @Test
    void testFindByIdent_unknownReturnsEmpty() {
        List<Waypoint> results = loader.findByIdent("NONEXISTENT");
        assertTrue(results.isEmpty());
    }

    @Test
    void testFindClosest_returnsNearestMatch() {
        // KATLA is at 33.636700, -84.427800
        Optional<Waypoint> closest = loader.findClosest("KATLA", 33.64, -84.43);
        assertTrue(closest.isPresent());
        assertEquals("KATLA", closest.get().getId());
    }

    @Test
    void testAllFixesHaveValidCoordinates() {
        for (Waypoint wp : loader.getGlobalFixes()) {
            assertTrue(wp.getLatitude() >= -90 && wp.getLatitude() <= 90,
                    "Latitude must be in [-90, 90] for " + wp.getId());
            assertTrue(wp.getLongitude() >= -180 && wp.getLongitude() <= 180,
                    "Longitude must be in [-180, 180] for " + wp.getId());
            assertNotNull(wp.getId(), "Fix ID must not be null");
            assertFalse(wp.getId().isEmpty(), "Fix ID must not be empty");
        }
    }
}
