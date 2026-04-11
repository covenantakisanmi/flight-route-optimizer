package com.fyp.project.model;

public  class WeatherData {
    private double windKph;
    private double gustKph;
    private double pressureMb;
    private int humidity;
    private int cloud;
    private int chanceOfRain;
    private int chanceOfSnow;
    private double visKm;
    private double uv;
    private double precipMm;
    private double snowCm;

    // Constructor, getters, and setters for weather parameters
    public WeatherData(double windKph, double gustKph, double pressureMb, int humidity, int cloud, int chanceOfRain, int chanceOfSnow, double visKm, double uv, double precipMm, double snowCm) {
        this.windKph = windKph;
        this.gustKph = gustKph;
        this.pressureMb = pressureMb;
        this.humidity = humidity;
        this.cloud = cloud;
        this.chanceOfRain = chanceOfRain;
        this.chanceOfSnow = chanceOfSnow;
        this.visKm = visKm;
        this.uv = uv;
        this.precipMm = precipMm;
        this.snowCm = snowCm;
    }

    public double getWindKph() {
        return windKph;
    }

    public double getGustKph() {
        return gustKph;
    }

    public double getPressureMb() {
        return pressureMb;
    }

    public int getHumidity() {
        return humidity;
    }

    public int getCloud() {
        return cloud;
    }

    public int getChanceOfRain() {
        return chanceOfRain;
    }

    public int getChanceOfSnow() {
        return chanceOfSnow;
    }

    public double getVisKm() {
        return visKm;
    }

    public double getUv() {
        return uv;
    }

    public double getPrecipMm() {
        return precipMm;
    }

    public double getSnowCm() {
        return snowCm;
    }
}
