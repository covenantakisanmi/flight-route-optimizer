package com.fyp.project.algorithm;

import com.fyp.project.model.UpperAirSample;

/**
 * Richardson-number-based Clear Air Turbulence (CAT) indicator.
 *
 * Computes the gradient Richardson number between two pressure levels:
 *   Ri = N² / S²
 * where:
 *   N² = (g/θ)(dθ/dz)  is the Brunt-Väisälä frequency squared (static stability)
 *   S² = (du/dz)² + (dv/dz)²  is the vertical wind shear squared
 *
 * Physical interpretation:
 *   Ri > 1.0  → stable, smooth air
 *   0.25 < Ri < 1.0  → marginally stable, light turbulence possible
 *   Ri < 0.25  → dynamic instability, moderate-to-severe CAT likely
 *   Ri < 0  → convective instability (negative N²)
 *
 * This is a pure function with no Spring dependencies — designed for unit testing.
 */
public class TurbulenceIndex {

    private static final double G = 9.80665;       // gravitational acceleration (m/s²)
    private static final double CP = 1004.0;        // specific heat of dry air at constant pressure (J/(kg·K))
    private static final double KAPPA = 0.286;      // R/cp = 2/7 for dry air

    private TurbulenceIndex() {} // utility class

    /**
     * Compute a 0–100 turbulence score from an upper-air sample.
     * 0 = smooth, 100 = extreme turbulence.
     *
     * @param sample upper-air data at two bracketing pressure levels
     * @return turbulence score [0, 100]
     */
    public static double computeScore(UpperAirSample sample) {
        double ri = computeRichardsonNumber(sample);
        return mapRiToScore(ri);
    }

    /**
     * Compute the gradient Richardson number from the sample.
     * Returns Double.POSITIVE_INFINITY if wind shear is effectively zero (very stable).
     */
    public static double computeRichardsonNumber(UpperAirSample sample) {
        double dz = sample.geoHeightUpperM() - sample.geoHeightLowerM();
        if (dz <= 0) {
            // Invalid geopotential height data — cannot compute
            return 1.0; // default to mildly stable
        }

        // Potential temperature: θ = T * (1000/p)^κ
        double thetaLower = sample.tempLowerK() * Math.pow(1000.0 / sample.pressureLowerHPa(), KAPPA);
        double thetaUpper = sample.tempUpperK() * Math.pow(1000.0 / sample.pressureUpperHPa(), KAPPA);
        double thetaMean = (thetaLower + thetaUpper) / 2.0;

        // Brunt-Väisälä frequency squared: N² = (g/θ_mean) * (dθ/dz)
        double dTheta = thetaUpper - thetaLower;
        double nSquared = (G / thetaMean) * (dTheta / dz);

        // Vertical wind shear squared: S² = ((du/dz)² + (dv/dz)²)
        double duDz = (sample.uWindUpperMs() - sample.uWindLowerMs()) / dz;
        double dvDz = (sample.vWindUpperMs() - sample.vWindLowerMs()) / dz;
        double shearSquared = duDz * duDz + dvDz * dvDz;

        if (shearSquared < 1e-12) {
            // Near-zero wind shear — atmosphere is dominated by static stability
            if (nSquared > 0) return Double.POSITIVE_INFINITY; // very stable, no turbulence
            if (nSquared < 0) return -1.0; // convectively unstable even without shear
            return 1.0; // neutral
        }

        return nSquared / shearSquared;
    }

    /**
     * Compute vertical wind shear magnitude in m/s (total vector difference, not per meter).
     * Useful for the explainability panel.
     */
    public static double computeWindShearMs(UpperAirSample sample) {
        double du = sample.uWindUpperMs() - sample.uWindLowerMs();
        double dv = sample.vWindUpperMs() - sample.vWindLowerMs();
        return Math.sqrt(du * du + dv * dv);
    }

    /**
     * Map Richardson number to a 0–100 turbulence score using smooth interpolation.
     *
     * Ri < 0       → 90–100 (convective instability, severe)
     * 0 ≤ Ri < 0.1 → 80–90  (strong dynamic instability, severe)
     * 0.1 ≤ Ri < 0.25 → 50–80 (moderate CAT likely)
     * 0.25 ≤ Ri < 1.0 → 10–50 (light turbulence possible)
     * Ri ≥ 1.0     → 0–10  (smooth)
     */
    static double mapRiToScore(double ri) {
        if (Double.isInfinite(ri) && ri > 0) return 0.0;
        if (Double.isNaN(ri)) return 50.0; // unknown → moderate default

        if (ri < 0) {
            // Convective instability — clamp to [90, 100]
            // More negative = more unstable
            double severity = Math.min(1.0, Math.abs(ri) / 0.5);
            return 90.0 + severity * 10.0;
        }
        if (ri < 0.1) {
            // Strong dynamic instability: 80–90
            double t = ri / 0.1; // 0..1
            return 90.0 - t * 10.0; // 90..80
        }
        if (ri < 0.25) {
            // Moderate CAT likely: 50–80
            double t = (ri - 0.1) / 0.15; // 0..1
            return 80.0 - t * 30.0; // 80..50
        }
        if (ri < 1.0) {
            // Light turbulence possible: 10–50
            double t = (ri - 0.25) / 0.75; // 0..1
            return 50.0 - t * 40.0; // 50..10
        }
        if (ri < 4.0) {
            // Mostly smooth: 0–10
            double t = (ri - 1.0) / 3.0; // 0..1
            return 10.0 - t * 10.0; // 10..0
        }
        return 0.0; // very stable
    }
}
