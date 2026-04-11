package com.fyp.project.dto;

import java.util.List;

public record OptimizeResponse(
        String routeDistance,
        List<WaypointDTO> fixes,
        int severeWaypoints,
        double avgSeverity,
        OptimizationMetrics metrics,
        List<ParetoPoint> paretoFrontier
) {}
