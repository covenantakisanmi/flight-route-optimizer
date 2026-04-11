package com.fyp.project.dto;

public record AirportDTO(
        String icao,
        String iata,
        String name,
        String country,
        double latitude,
        double longitude
) {}
