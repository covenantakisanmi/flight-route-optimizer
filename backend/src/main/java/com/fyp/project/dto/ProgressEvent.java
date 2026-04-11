package com.fyp.project.dto;

/**
 * Server-Sent Event payload for optimization progress tracking.
 */
public record ProgressEvent(
        String phase,    // CORRIDOR, FILTERING, WEATHER, OPTIMIZING, PATHFINDING, COMPLETE
        String message,  // Human-readable status
        int current,     // Progress numerator (e.g., batch 3)
        int total        // Progress denominator (e.g., 19 batches)
) {
    public ProgressEvent(String phase, String message) {
        this(phase, message, 0, 0);
    }
}
