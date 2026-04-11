package com.fyp.project.service;

import com.fyp.project.model.UpperAirSample;
import org.junit.jupiter.api.Test;

import java.time.LocalDateTime;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;

class UpperAirWeatherServiceTest {

    private final UpperAirWeatherService service = new UpperAirWeatherService();

    @Test
    void buildUrl_containsAllParameters() {
        LocalDateTime time = LocalDateTime.of(2025, 6, 15, 14, 0);
        String url = service.buildUrl(40.6413, -73.7781, time);

        assertTrue(url.contains("latitude=40.6413"), "Should include latitude");
        assertTrue(url.contains("longitude=-73.7781"), "Should include longitude");
        assertTrue(url.contains("start_date=2025-06-15"), "Should include date");
        assertTrue(url.contains("end_date=2025-06-15"), "Should include end date");
        assertTrue(url.contains("temperature_300hPa"), "Should request 300hPa temperature");
        assertTrue(url.contains("temperature_250hPa"), "Should request 250hPa temperature");
        assertTrue(url.contains("windspeed_300hPa"), "Should request 300hPa wind speed");
        assertTrue(url.contains("windspeed_250hPa"), "Should request 250hPa wind speed");
        assertTrue(url.contains("winddirection_300hPa"), "Should request 300hPa wind direction");
        assertTrue(url.contains("geopotential_height_300hPa"), "Should request 300hPa geoheight");
        assertTrue(url.contains("geopotential_height_250hPa"), "Should request 250hPa geoheight");
    }

    @Test
    void parseResponse_validJson_returnsSample() {
        String json = """
                {
                  "hourly": {
                    "time": ["2025-06-15T12:00", "2025-06-15T13:00", "2025-06-15T14:00", "2025-06-15T15:00"],
                    "temperature_300hPa": [-45.0, -44.5, -44.0, -43.5],
                    "windspeed_300hPa": [80.0, 82.0, 85.0, 83.0],
                    "winddirection_300hPa": [270.0, 272.0, 275.0, 273.0],
                    "geopotential_height_300hPa": [9160.0, 9162.0, 9164.0, 9163.0],
                    "temperature_250hPa": [-52.0, -51.5, -51.0, -50.5],
                    "windspeed_250hPa": [100.0, 102.0, 105.0, 103.0],
                    "winddirection_250hPa": [280.0, 282.0, 285.0, 283.0],
                    "geopotential_height_250hPa": [10360.0, 10362.0, 10364.0, 10363.0]
                  }
                }
                """;

        LocalDateTime target = LocalDateTime.of(2025, 6, 15, 14, 0);
        Optional<UpperAirSample> result = service.parseResponse(json, 40.0, -74.0, target);

        assertTrue(result.isPresent(), "Should parse valid response");
        UpperAirSample s = result.get();

        // At index 2 (14:00): temp_300 = -44.0°C → K = 229.15
        assertEquals(229.15, s.tempLowerK(), 0.01, "Lower temp should be converted to Kelvin");
        assertEquals(300, s.pressureLowerHPa());
        assertEquals(250, s.pressureUpperHPa());
        assertEquals(9164.0, s.geoHeightLowerM(), 0.1);
        assertEquals(10364.0, s.geoHeightUpperM(), 0.1);
    }

    @Test
    void parseResponse_selectsNearestHour() {
        String json = """
                {
                  "hourly": {
                    "time": ["2025-06-15T12:00", "2025-06-15T13:00", "2025-06-15T14:00"],
                    "temperature_300hPa": [-45.0, -44.5, -44.0],
                    "windspeed_300hPa": [80.0, 82.0, 85.0],
                    "winddirection_300hPa": [270.0, 272.0, 275.0],
                    "geopotential_height_300hPa": [9160.0, 9162.0, 9164.0],
                    "temperature_250hPa": [-52.0, -51.5, -51.0],
                    "windspeed_250hPa": [100.0, 102.0, 105.0],
                    "winddirection_250hPa": [280.0, 282.0, 285.0],
                    "geopotential_height_250hPa": [10360.0, 10362.0, 10364.0]
                  }
                }
                """;

        // Target 12:20 — should pick index 0 (12:00, 20 min away) over index 1 (13:00, 40 min away)
        LocalDateTime target = LocalDateTime.of(2025, 6, 15, 12, 20);
        Optional<UpperAirSample> result = service.parseResponse(json, 40.0, -74.0, target);

        assertTrue(result.isPresent());
        // Index 0: temp_300 = -45.0°C → 228.15K
        assertEquals(228.15, result.get().tempLowerK(), 0.01);
    }

    @Test
    void parseResponse_invalidJson_returnsEmpty() {
        Optional<UpperAirSample> result = service.parseResponse(
                "not valid json", 40.0, -74.0, LocalDateTime.now());
        assertTrue(result.isEmpty());
    }

    @Test
    void parseResponse_missingField_returnsEmpty() {
        String json = """
                {
                  "hourly": {
                    "time": ["2025-06-15T14:00"],
                    "temperature_300hPa": [-44.0]
                  }
                }
                """;
        Optional<UpperAirSample> result = service.parseResponse(
                json, 40.0, -74.0, LocalDateTime.of(2025, 6, 15, 14, 0));
        assertTrue(result.isEmpty(), "Should return empty for incomplete data");
    }
}
