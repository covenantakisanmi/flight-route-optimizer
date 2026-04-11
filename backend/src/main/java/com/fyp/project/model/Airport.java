package com.fyp.project.model;

public record Airport(
        String icao,
        String iata,
        String name,
        String country,
        String region,
        double latitude,
        double longitude,
        int elevationFt,
        String type
) {}
