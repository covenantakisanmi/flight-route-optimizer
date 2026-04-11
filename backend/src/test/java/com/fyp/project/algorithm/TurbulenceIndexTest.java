package com.fyp.project.algorithm;

import com.fyp.project.model.UpperAirSample;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

import static org.junit.jupiter.api.Assertions.*;

class TurbulenceIndexTest {

    /**
     * Helper: build an UpperAirSample directly from physical values (already in SI units).
     */
    private UpperAirSample sample(double tempLowerK, double uWindLowerMs, double vWindLowerMs, double geoHeightLowerM, int pressureLower,
                                   double tempUpperK, double uWindUpperMs, double vWindUpperMs, double geoHeightUpperM, int pressureUpper) {
        return new UpperAirSample(40.0, -74.0,
                tempLowerK, uWindLowerMs, vWindLowerMs, geoHeightLowerM, pressureLower,
                tempUpperK, uWindUpperMs, vWindUpperMs, geoHeightUpperM, pressureUpper);
    }

    @Test
    void stableAtmosphere_lowScore() {
        // Stable: warm lower level, gentle wind change, large height gap
        // θ increases with height (stable), small wind shear → high Ri → low score
        UpperAirSample s = sample(
                228.0, 20.0, 5.0, 9164.0, 300,
                222.0, 22.0, 6.0, 10363.0, 250);
        double score = TurbulenceIndex.computeScore(s);
        double ri = TurbulenceIndex.computeRichardsonNumber(s);
        assertTrue(ri > 1.0, "Ri should be > 1.0 for stable atmosphere, got " + ri);
        assertTrue(score < 20, "Score should be low for stable, got " + score);
    }

    @Test
    void highShear_highScore() {
        // Strong wind shear with moderate stability → low Ri → high score
        UpperAirSample s = sample(
                228.0, 10.0, 5.0, 9164.0, 300,
                222.0, 50.0, -20.0, 10363.0, 250);
        double score = TurbulenceIndex.computeScore(s);
        double ri = TurbulenceIndex.computeRichardsonNumber(s);
        assertTrue(ri < 0.25, "Ri should be < 0.25 for high shear, got " + ri);
        assertTrue(score > 50, "Score should be high for turbulent conditions, got " + score);
    }

    @Test
    void convectiveInstability_veryHighScore() {
        // Temperature inversion removed: θ decreases with height → negative N² → Ri < 0
        // Make upper level warmer in absolute terms but at lower pressure so θ might still decrease
        // Actually: for θ to decrease, we need tempUpper much colder relative to what (1000/p)^κ gives
        // At 300hPa: θ = 228 * (1000/300)^0.286 ≈ 228 * 1.367 ≈ 311.7
        // At 250hPa: θ = 210 * (1000/250)^0.286 ≈ 210 * 1.431 ≈ 300.5
        // θ decreases → negative N² → convective instability
        UpperAirSample s = sample(
                228.0, 20.0, 5.0, 9164.0, 300,
                210.0, 25.0, 8.0, 10363.0, 250);
        double ri = TurbulenceIndex.computeRichardsonNumber(s);
        assertTrue(ri < 0, "Ri should be negative for convective instability, got " + ri);
        double score = TurbulenceIndex.computeScore(s);
        assertTrue(score >= 90, "Score should be ≥90 for convective instability, got " + score);
    }

    @Test
    void zeroShear_stableAtmosphere_zeroScore() {
        // No wind shear + stable → Ri = +∞ → score = 0
        UpperAirSample s = sample(
                228.0, 20.0, 5.0, 9164.0, 300,
                222.0, 20.0, 5.0, 10363.0, 250);
        double ri = TurbulenceIndex.computeRichardsonNumber(s);
        assertTrue(Double.isInfinite(ri) && ri > 0, "Ri should be +∞ for zero shear stable");
        assertEquals(0.0, TurbulenceIndex.computeScore(s));
    }

    @Test
    void invalidHeight_returnsMildlyStable() {
        // dz = 0 → default Ri = 1.0
        UpperAirSample s = sample(
                228.0, 20.0, 5.0, 9164.0, 300,
                222.0, 30.0, 5.0, 9164.0, 250); // same height
        double ri = TurbulenceIndex.computeRichardsonNumber(s);
        assertEquals(1.0, ri, "Should default to 1.0 for invalid height data");
    }

    @Test
    void windShearComputation() {
        UpperAirSample s = sample(
                228.0, 10.0, 0.0, 9164.0, 300,
                222.0, 30.0, 0.0, 10363.0, 250);
        double shear = TurbulenceIndex.computeWindShearMs(s);
        assertEquals(20.0, shear, 0.01, "Wind shear should be 20 m/s");
    }

    @Test
    void mapRiToScore_posInfinity_returnsZero() {
        assertEquals(0.0, TurbulenceIndex.mapRiToScore(Double.POSITIVE_INFINITY));
    }

    @Test
    void mapRiToScore_nan_returnsFifty() {
        assertEquals(50.0, TurbulenceIndex.mapRiToScore(Double.NaN));
    }

    @ParameterizedTest
    @CsvSource({
            "-0.5,  100.0",  // very negative → 100
            "-0.25, 95.0",   // moderately negative → 95
            "0.0,   90.0",   // zero → 90
            "0.05,  85.0",   // small positive → 85
            "0.1,   80.0",   // boundary → 80
            "0.25,  50.0",   // CAT threshold → 50
            "1.0,   10.0",   // light turbulence boundary → 10
            "4.0,   0.0",    // very stable → 0
            "10.0,  0.0"     // extremely stable → 0
    })
    void mapRiToScore_keyPoints(double ri, double expectedScore) {
        assertEquals(expectedScore, TurbulenceIndex.mapRiToScore(ri), 0.01,
                "Ri=" + ri + " should map to score " + expectedScore);
    }

    @Test
    void moderateCAT_scoreBetween50and80() {
        // Ri = 0.15 (between 0.1 and 0.25) → score between 50 and 80
        double score = TurbulenceIndex.mapRiToScore(0.15);
        assertTrue(score >= 50 && score <= 80, "Ri=0.15 score should be 50-80, got " + score);
    }

    @Test
    void lightTurbulence_scoreBetween10and50() {
        // Ri = 0.5 (between 0.25 and 1.0) → score between 10 and 50
        double score = TurbulenceIndex.mapRiToScore(0.5);
        assertTrue(score >= 10 && score <= 50, "Ri=0.5 score should be 10-50, got " + score);
    }
}
