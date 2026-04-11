package com.fyp.project.dto;

import java.util.List;

public record RouteResponse(
        String routeDistance,
        List<WaypointDTO> fixes,
        String departureAirport,
        String destinationAirport
) {}
