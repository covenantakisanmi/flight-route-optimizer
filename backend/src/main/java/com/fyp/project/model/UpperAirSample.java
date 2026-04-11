package com.fyp.project.model;

/**
 * Upper-air meteorological sample at two pressure levels, used for Richardson number calculation.
 * Temperatures in Kelvin, wind speeds in m/s, geopotential heights in meters.
 */
public record UpperAirSample(
        double latitude,
        double longitude,
        // Lower level (e.g., 300 hPa ~ FL300)
        double tempLowerK,
        double uWindLowerMs,
        double vWindLowerMs,
        double geoHeightLowerM,
        int pressureLowerHPa,
        // Upper level (e.g., 250 hPa ~ FL340)
        double tempUpperK,
        double uWindUpperMs,
        double vWindUpperMs,
        double geoHeightUpperM,
        int pressureUpperHPa
) {
    /**
     * Create from Open-Meteo response values (speed+direction in km/h, temp in Celsius).
     */
    public static UpperAirSample fromOpenMeteo(
            double lat, double lon,
            double tempLowerC, double windSpeedLowerKmh, double windDirLower, double geoHeightLower, int pressureLower,
            double tempUpperC, double windSpeedUpperKmh, double windDirUpper, double geoHeightUpper, int pressureUpper) {

        // Convert wind speed from km/h to m/s
        double speedLowerMs = windSpeedLowerKmh / 3.6;
        double speedUpperMs = windSpeedUpperKmh / 3.6;

        // Decompose into U/V components (meteorological convention: direction is where wind comes FROM)
        double uLower = -speedLowerMs * Math.sin(Math.toRadians(windDirLower));
        double vLower = -speedLowerMs * Math.cos(Math.toRadians(windDirLower));
        double uUpper = -speedUpperMs * Math.sin(Math.toRadians(windDirUpper));
        double vUpper = -speedUpperMs * Math.cos(Math.toRadians(windDirUpper));

        // Convert temperature from Celsius to Kelvin
        double tempLowerK = tempLowerC + 273.15;
        double tempUpperK = tempUpperC + 273.15;

        return new UpperAirSample(lat, lon,
                tempLowerK, uLower, vLower, geoHeightLower, pressureLower,
                tempUpperK, uUpper, vUpper, geoHeightUpper, pressureUpper);
    }
}
