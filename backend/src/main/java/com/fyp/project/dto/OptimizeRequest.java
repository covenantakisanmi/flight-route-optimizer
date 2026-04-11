package com.fyp.project.dto;

public record OptimizeRequest(
        RouteResponse originalRoute,
        String departureTime,
        int cruiseAltitudeFt,
        String algorithm  // "GA" or "NSGA-II", default "NSGA-II"
) {
    public OptimizeRequest {
        if (cruiseAltitudeFt <= 0) cruiseAltitudeFt = 35000;
        if (algorithm == null || algorithm.isBlank()) algorithm = "NSGA-II";
    }
}
