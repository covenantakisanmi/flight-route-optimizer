package com.fyp.project.algorithm;

import com.fyp.project.model.WeatherData;

@Deprecated(since = "2.0", forRemoval = false)
public class TurbulencePrediction {

    // Weights normalized to sum to exactly 1.0
    private static final double WEIGHT_WIND_SPEED = 0.22;
    private static final double WEIGHT_GUST_SPEED = 0.18;
    private static final double WEIGHT_PRESSURE = 0.10;
    private static final double WEIGHT_HUMIDITY = 0.05;
    private static final double WEIGHT_CLOUD_COVER = 0.10;
    private static final double WEIGHT_CHANCE_OF_RAIN = 0.05;
    private static final double WEIGHT_CHANCE_OF_SNOW = 0.05;
    private static final double WEIGHT_VISIBILITY = 0.13;
    private static final double WEIGHT_UV_INDEX = 0.04;
    private static final double WEIGHT_PRECIP_AMOUNT = 0.04;
    private static final double WEIGHT_SNOW_AMOUNT = 0.04;
    // Sum = 1.00

    public static double predictTurbulencePercentage(WeatherData data) {
        if (data == null) return 0.0;

        double turbulenceScore = WEIGHT_WIND_SPEED * normalizeWindSpeed(data.getWindKph())
                + WEIGHT_GUST_SPEED * normalizeGustSpeed(data.getGustKph())
                + WEIGHT_PRESSURE * normalizePressure(data.getPressureMb())
                + WEIGHT_HUMIDITY * normalizeHumidity(data.getHumidity())
                + WEIGHT_CLOUD_COVER * normalizeCloudCover(data.getCloud())
                + WEIGHT_CHANCE_OF_RAIN * normalizeChanceOfRain(data.getChanceOfRain())
                + WEIGHT_CHANCE_OF_SNOW * normalizeChanceOfSnow(data.getChanceOfSnow())
                + WEIGHT_VISIBILITY * normalizeVisibility(data.getVisKm())
                + WEIGHT_UV_INDEX * normalizeUVIndex(data.getUv())
                + WEIGHT_PRECIP_AMOUNT * normalizePrecipAmount(data.getPrecipMm())
                + WEIGHT_SNOW_AMOUNT * normalizeSnowAmount(data.getSnowCm());

        return Math.min(100.0, turbulenceScore * 100);
    }

    private static double normalizeWindSpeed(double windKph) {
        return Math.min(1.0, windKph / 50.0);
    }

    private static double normalizeGustSpeed(double gustKph) {
        return Math.min(1.0, gustKph / 30.0);
    }

    private static double normalizePressure(double pressureMb) {
        // Standard sea-level pressure is 1013.25 mb
        return Math.min(1.0, Math.abs(pressureMb - 1013.25) / 25.0);
    }

    private static double normalizeHumidity(int humidity) {
        return humidity / 100.0;
    }

    private static double normalizeCloudCover(int cloud) {
        return cloud / 100.0;
    }

    private static double normalizeChanceOfRain(int chanceOfRain) {
        return chanceOfRain / 100.0;
    }

    private static double normalizeChanceOfSnow(int chanceOfSnow) {
        return chanceOfSnow / 100.0;
    }

    private static double normalizeVisibility(double visKm) {
        return 1.0 - Math.min(1.0, visKm / 10.0);
    }

    private static double normalizeUVIndex(double uv) {
        return Math.min(1.0, uv / 10.0);
    }

    private static double normalizePrecipAmount(double precipMm) {
        return Math.min(1.0, precipMm / 50.0);
    }

    private static double normalizeSnowAmount(double snowCm) {
        return Math.min(1.0, snowCm / 30.0);
    }
}
