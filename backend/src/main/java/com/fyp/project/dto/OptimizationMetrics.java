package com.fyp.project.dto;

public record OptimizationMetrics(
        String algorithm,
        int populationSize,
        int generations,
        long runtimeMs,
        int paretoFrontSize
) {}
