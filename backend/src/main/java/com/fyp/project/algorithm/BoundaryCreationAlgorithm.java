package com.fyp.project.algorithm;

import com.fyp.project.util.GeoUtils;

public class BoundaryCreationAlgorithm {

    public static double[][] constructRectangleBoundary(double[][] waypoints, double paddingPercent, double[] startPoint, double[] endPoint) {
        // Find the two extreme waypoints (furthest perpendicular distance from the route line)
        double[] extremePoint1 = findExtremePoint(waypoints, startPoint, endPoint);
        double[] extremePoint2 = findExtremePoint(waypoints, endPoint, startPoint);

        // Add padding to expand the boundary
        double[] padded1 = addPadding(startPoint, extremePoint1, paddingPercent);
        double[] padded2 = addPadding(endPoint, extremePoint2, paddingPercent);

        return new double[][]{
                startPoint,
                endPoint,
                {padded1[0], padded1[1]},
                {padded2[0], padded2[1]}
        };
    }

    static double[] findExtremePoint(double[][] waypoints, double[] pointA, double[] pointB) {
        double maxDistance = -1;
        double[] extremePoint = pointA; // fallback to pointA instead of null
        for (double[] point : waypoints) {
            if (point == null) continue;
            double dist = GeoUtils.crossTrackDistanceKM(pointA[0], pointA[1], pointB[0], pointB[1], point[0], point[1]);
            if (dist > maxDistance) {
                maxDistance = dist;
                extremePoint = point;
            }
        }
        return extremePoint;
    }

    private static double[] addPadding(double[] from, double[] to, double paddingPercent) {
        double distance = GeoUtils.haversineKM(from[0], from[1], to[0], to[1]);
        double paddingDistance = distance * (paddingPercent / 100.0);

        double bearing = GeoUtils.initialBearing(from[0], from[1], to[0], to[1]);

        // Extend perpendicular to the bearing by padding distance
        double[] padded = GeoUtils.destinationPoint(to[0], to[1], bearing + 90, paddingDistance);
        return padded;
    }
}
