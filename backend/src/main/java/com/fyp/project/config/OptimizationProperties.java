package com.fyp.project.config;

import org.springframework.boot.context.properties.ConfigurationProperties;

@ConfigurationProperties(prefix = "optimizer")
public class OptimizationProperties {

    // GA settings
    private int gaPopulationSize = 200;
    private int gaGenerations = 20;
    private int gaTournamentSize = 5;
    private double gaElitismFraction = 0.10;
    private double gaMutationRate = 0.05;
    private double gaCrossoverRate = 0.7;

    // A* settings
    private double minHopNm = 10.0;
    private double maxHopNm = 170.0;

    // Corridor settings
    private double corridorPaddingNm = 1.0;

    // Cruise settings
    private double cruiseSpeedKmh = 500.0;
    private int defaultAltitudeFt = 35000;

    // Weather settings
    private boolean upperAirEnabled = true;
    private int weatherCacheTtlMinutes = 30;

    // NSGA-II settings
    private int nsgaPopulationSize = 100;
    private int nsgaGenerations = 50;

    // Getters and setters
    public int getGaPopulationSize() { return gaPopulationSize; }
    public void setGaPopulationSize(int v) { this.gaPopulationSize = v; }

    public int getGaGenerations() { return gaGenerations; }
    public void setGaGenerations(int v) { this.gaGenerations = v; }

    public int getGaTournamentSize() { return gaTournamentSize; }
    public void setGaTournamentSize(int v) { this.gaTournamentSize = v; }

    public double getGaElitismFraction() { return gaElitismFraction; }
    public void setGaElitismFraction(double v) { this.gaElitismFraction = v; }

    public double getGaMutationRate() { return gaMutationRate; }
    public void setGaMutationRate(double v) { this.gaMutationRate = v; }

    public double getGaCrossoverRate() { return gaCrossoverRate; }
    public void setGaCrossoverRate(double v) { this.gaCrossoverRate = v; }

    public double getMinHopNm() { return minHopNm; }
    public void setMinHopNm(double v) { this.minHopNm = v; }

    public double getMaxHopNm() { return maxHopNm; }
    public void setMaxHopNm(double v) { this.maxHopNm = v; }

    public double getCorridorPaddingNm() { return corridorPaddingNm; }
    public void setCorridorPaddingNm(double v) { this.corridorPaddingNm = v; }

    public double getCruiseSpeedKmh() { return cruiseSpeedKmh; }
    public void setCruiseSpeedKmh(double v) { this.cruiseSpeedKmh = v; }

    public int getDefaultAltitudeFt() { return defaultAltitudeFt; }
    public void setDefaultAltitudeFt(int v) { this.defaultAltitudeFt = v; }

    public boolean isUpperAirEnabled() { return upperAirEnabled; }
    public void setUpperAirEnabled(boolean v) { this.upperAirEnabled = v; }

    public int getWeatherCacheTtlMinutes() { return weatherCacheTtlMinutes; }
    public void setWeatherCacheTtlMinutes(int v) { this.weatherCacheTtlMinutes = v; }

    public int getNsgaPopulationSize() { return nsgaPopulationSize; }
    public void setNsgaPopulationSize(int v) { this.nsgaPopulationSize = v; }

    public int getNsgaGenerations() { return nsgaGenerations; }
    public void setNsgaGenerations(int v) { this.nsgaGenerations = v; }
}
