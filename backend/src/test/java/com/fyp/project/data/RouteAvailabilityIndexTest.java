package com.fyp.project.data;

import com.fyp.project.model.Airline;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.*;

class RouteAvailabilityIndexTest {

    private RouteAvailabilityIndex index;

    @BeforeEach
    void setUp() {
        index = new RouteAvailabilityIndex();
        index.init();
    }

    @Test
    void testLoadAirlines_excludesInactive() {
        // DFT (Defunct Air) has active=N
        assertTrue(index.findAirline("DFT").isEmpty(), "Inactive airlines should be excluded");
    }

    @Test
    void testLoadAirlines_includesActive() {
        assertTrue(index.findAirline("AAL").isPresent(), "American Airlines should be loaded");
        assertTrue(index.findAirline("BAW").isPresent(), "British Airways should be loaded");
    }

    @Test
    void testFindAirline_byIata() {
        assertTrue(index.findAirline("AA").isPresent(), "Should find by IATA code");
        assertEquals("American Airlines", index.findAirline("AA").get().name());
    }

    @Test
    void testGetDestinations_returnsKnownRoutes() {
        // ATL has routes to JFK and DEN in fixture
        Set<String> dests = index.getDestinations("ATL");
        assertTrue(dests.contains("JFK"), "ATL should have JFK as destination");
        assertTrue(dests.contains("DEN"), "ATL should have DEN as destination");
    }

    @Test
    void testGetDestinations_unknownOriginReturnsEmpty() {
        Set<String> dests = index.getDestinations("ZZZZ");
        assertTrue(dests.isEmpty());
    }

    @Test
    void testGetAirlines_returnsOperatingCarriers() {
        List<Airline> airlines = index.getAirlines("JFK", "LHR");
        assertFalse(airlines.isEmpty(), "JFK-LHR should have airlines");
        assertTrue(airlines.stream().anyMatch(a -> a.icao().equals("BAW")),
                "British Airways should fly JFK-LHR");
    }

    @Test
    void testGetAirlines_noRouteReturnsEmpty() {
        List<Airline> airlines = index.getAirlines("ATL", "LHR");
        assertTrue(airlines.isEmpty(), "No ATL-LHR route in fixture");
    }

    @Test
    void testRouteExists() {
        assertTrue(index.routeExists("JFK", "LHR"));
        assertFalse(index.routeExists("ATL", "LHR"));
    }

    @Test
    void testGetAirlineCount() {
        // 6 active airlines in fixture (Defunct excluded)
        assertEquals(6, index.getAirlineCount());
    }
}
