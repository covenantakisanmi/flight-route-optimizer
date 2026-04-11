package com.fyp.project.dto;

public record WaypointDTO(
        String name,
        double latitude,
        double longitude,
        String type,
        double distanceThisLeg,
        double outboundCourse,
        double distanceFromOrigin,
        double distanceToDestination,
        double turbulenceSeverity,
        Double richardsonNumber,
        Double windShearMs,
        String scoringMethod
) {}
