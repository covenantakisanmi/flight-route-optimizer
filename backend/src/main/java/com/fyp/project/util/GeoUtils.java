package com.fyp.project.util;

public class GeoUtils {

    private static final double EARTH_RADIUS_KM = 6371.0;
    private static final double KM_TO_NM = 0.539957;

    /**
     * Haversine distance in nautical miles between two points given in degrees.
     */
    public static double haversineNM(double lat1, double lon1, double lat2, double lon2) {
        return haversineKM(lat1, lon1, lat2, lon2) * KM_TO_NM;
    }

    /**
     * Haversine distance in kilometres between two points given in degrees.
     */
    public static double haversineKM(double lat1, double lon1, double lat2, double lon2) {
        double dLat = Math.toRadians(lat2 - lat1);
        double dLon = Math.toRadians(lon2 - lon1);
        double a = Math.sin(dLat / 2) * Math.sin(dLat / 2)
                + Math.cos(Math.toRadians(lat1)) * Math.cos(Math.toRadians(lat2))
                * Math.sin(dLon / 2) * Math.sin(dLon / 2);
        double c = 2 * Math.atan2(Math.sqrt(a), Math.sqrt(1 - a));
        return EARTH_RADIUS_KM * c;
    }

    /**
     * Initial bearing in degrees from point 1 to point 2 (inputs in degrees).
     */
    public static double initialBearing(double lat1, double lon1, double lat2, double lon2) {
        double dLon = Math.toRadians(lon2 - lon1);
        double y = Math.sin(dLon) * Math.cos(Math.toRadians(lat2));
        double x = Math.cos(Math.toRadians(lat1)) * Math.sin(Math.toRadians(lat2))
                - Math.sin(Math.toRadians(lat1)) * Math.cos(Math.toRadians(lat2)) * Math.cos(dLon);
        return (Math.toDegrees(Math.atan2(y, x)) + 360) % 360;
    }

    /**
     * Cross-track distance (perpendicular distance) from a point to a great-circle path.
     * All inputs in degrees. Returns distance in km.
     */
    public static double crossTrackDistanceKM(double pathLat1, double pathLon1,
                                               double pathLat2, double pathLon2,
                                               double pointLat, double pointLon) {
        double d13 = haversineKM(pathLat1, pathLon1, pointLat, pointLon) / EARTH_RADIUS_KM;
        double bearing13 = Math.toRadians(initialBearing(pathLat1, pathLon1, pointLat, pointLon));
        double bearing12 = Math.toRadians(initialBearing(pathLat1, pathLon1, pathLat2, pathLon2));
        return Math.abs(Math.asin(Math.sin(d13) * Math.sin(bearing13 - bearing12)) * EARTH_RADIUS_KM);
    }

    /**
     * Compute a destination point given start (degrees), bearing (degrees), and distance (km).
     * Returns [lat, lon] in degrees.
     */
    public static double[] destinationPoint(double lat, double lon, double bearingDeg, double distanceKm) {
        double d = distanceKm / EARTH_RADIUS_KM;
        double brng = Math.toRadians(bearingDeg);
        double lat1 = Math.toRadians(lat);
        double lon1 = Math.toRadians(lon);

        double lat2 = Math.asin(Math.sin(lat1) * Math.cos(d) + Math.cos(lat1) * Math.sin(d) * Math.cos(brng));
        double lon2 = lon1 + Math.atan2(Math.sin(brng) * Math.sin(d) * Math.cos(lat1),
                Math.cos(d) - Math.sin(lat1) * Math.sin(lat2));

        return new double[]{Math.toDegrees(lat2), Math.toDegrees(lon2)};
    }
}
