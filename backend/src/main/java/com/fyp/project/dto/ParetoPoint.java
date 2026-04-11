package com.fyp.project.dto;

import java.util.List;

public record ParetoPoint(
        double turbulence,
        double distanceNm,
        int waypointCount,
        boolean recommended,
        List<WaypointDTO> fixes
) {}
