package com.fyp.project.model;

import java.time.*;
import java.util.Objects;

public class Waypoint {
    private String id;
    private String type;
    private double longitude;
    private double latitude;
    private LocalDateTime timestamp;
    private double turbulenceSeverity;
    private double richardsonNumber = Double.NaN;
    private double windShearMs = Double.NaN;
    private String scoringMethod; // "RICHARDSON", "SURFACE_WEATHER", or "DEFAULT"

    public Waypoint(String id, double longitude, double latitude) {
        this.id = id;
        this.longitude = longitude;
        this.latitude = latitude;
    }

    public String getId() {
        return id;
    }

    public void setId(String id) {
        this.id = id;
    }

    public double getLongitude() {
        return longitude;
    }

    public double getLatitude() {
        return latitude;
    }

    public double getTurbulenceSeverity() {
        return turbulenceSeverity;
    }

    public void setTurbulenceSeverity(double turbulenceSeverity) {
        this.turbulenceSeverity = turbulenceSeverity;
    }

    public void setLongitude(double longitude) {
        this.longitude = longitude;
    }

    public void setLatitude(double latitude) {
        this.latitude = latitude;
    }

    public LocalDateTime getTimestamp() {
        return timestamp;
    }

    public void setTimestamp(LocalDateTime timestamp) {
        this.timestamp = timestamp;
    }

    public String getType() {
        return type;
    }

    public void setType(String type) {
        this.type = type;
    }

    public double getRichardsonNumber() {
        return richardsonNumber;
    }

    public void setRichardsonNumber(double richardsonNumber) {
        this.richardsonNumber = richardsonNumber;
    }

    public double getWindShearMs() {
        return windShearMs;
    }

    public void setWindShearMs(double windShearMs) {
        this.windShearMs = windShearMs;
    }

    public String getScoringMethod() {
        return scoringMethod;
    }

    public void setScoringMethod(String scoringMethod) {
        this.scoringMethod = scoringMethod;
    }

    @Override
    public boolean equals(Object o) {
        if (this == o) return true;
        if (o == null || getClass() != o.getClass()) return false;
        Waypoint waypoint = (Waypoint) o;
        return Double.compare(waypoint.latitude, latitude) == 0
                && Double.compare(waypoint.longitude, longitude) == 0
                && Objects.equals(id, waypoint.id);
    }

    @Override
    public int hashCode() {
        return Objects.hash(id, latitude, longitude);
    }

    @Override
    public String toString() {
        return id + " (" + latitude + ", " + longitude + ")";
    }
}
