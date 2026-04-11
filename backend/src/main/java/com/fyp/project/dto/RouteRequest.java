package com.fyp.project.dto;

public record RouteRequest(
        String departureAirport,
        String destinationAirport,
        String airline,
        String departureTime
) {}
