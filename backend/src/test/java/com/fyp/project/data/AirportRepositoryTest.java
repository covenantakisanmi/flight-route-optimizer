package com.fyp.project.data;

import com.fyp.project.model.Airport;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;

class AirportRepositoryTest {

    private AirportRepository repo;

    @BeforeEach
    void setUp() {
        repo = new AirportRepository();
        repo.init();
    }

    @Test
    void testLoadAirports_filtersSmallAirports() {
        // ZZZZ is a small_airport — should be excluded
        Optional<Airport> zzzz = repo.findByIcao("ZZZZ");
        assertTrue(zzzz.isEmpty(), "Small airports should be filtered out");
    }

    @Test
    void testLoadAirports_loadsLargeAirports() {
        // KATL is a large_airport
        Optional<Airport> katl = repo.findByIcao("KATL");
        assertTrue(katl.isPresent(), "KATL should be loaded");
        assertEquals("Hartsfield-Jackson Atlanta International Airport", katl.get().name());
        assertEquals("ATL", katl.get().iata());
        assertEquals(33.6367, katl.get().latitude(), 0.01);
    }

    @Test
    void testFindByIata() {
        Optional<Airport> jfk = repo.findByIata("JFK");
        assertTrue(jfk.isPresent());
        assertEquals("KJFK", jfk.get().icao());
    }

    @Test
    void testSearchAirports_byIcaoPrefix() {
        List<Airport> results = repo.searchAirports("KJF", 10);
        assertFalse(results.isEmpty());
        assertTrue(results.stream().anyMatch(a -> a.icao().equals("KJFK")));
    }

    @Test
    void testSearchAirports_byName() {
        List<Airport> results = repo.searchAirports("Heathrow", 10);
        assertFalse(results.isEmpty());
        assertTrue(results.stream().anyMatch(a -> a.icao().equals("EGLL")));
    }

    @Test
    void testSearchAirports_byIata() {
        List<Airport> results = repo.searchAirports("CDG", 10);
        assertFalse(results.isEmpty());
        assertTrue(results.stream().anyMatch(a -> a.icao().equals("LFPG")));
    }

    @Test
    void testSearchAirports_respectsLimit() {
        List<Airport> results = repo.searchAirports("K", 3);
        assertTrue(results.size() <= 3);
    }

    @Test
    void testSearchAirports_tooShortQuery() {
        List<Airport> results = repo.searchAirports("K", 10);
        // Single char query should return empty
        assertTrue(results.isEmpty());
    }

    @Test
    void testGetAirportCount() {
        // Fixture has 10 large/medium airports (ZZZZ excluded)
        assertEquals(10, repo.getAirportCount());
    }
}
