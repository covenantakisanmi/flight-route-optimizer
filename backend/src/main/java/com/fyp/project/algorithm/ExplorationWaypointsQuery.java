package com.fyp.project.algorithm;

import com.fyp.project.model.Waypoint;
import com.opencsv.CSVReader;
import com.opencsv.exceptions.CsvValidationException;
import org.locationtech.jts.geom.*;
import org.locationtech.jts.geom.impl.CoordinateArraySequence;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.io.FileReader;
import java.io.IOException;
import java.util.ArrayList;
import java.util.List;

public class ExplorationWaypointsQuery {

    private static final Logger log = LoggerFactory.getLogger(ExplorationWaypointsQuery.class);

    /**
     * Filter an in-memory list of waypoints to those inside the given boundary polygon.
     * This is the preferred method — uses pre-loaded data from NavDataLoader.
     */
    public static List<Waypoint> filterWaypoints(List<Waypoint> allWaypoints, double[][] boundary) {
        Coordinate[] coordinates = convertBoundaryToCoordinates(boundary);
        GeometryFactory geometryFactory = new GeometryFactory();
        LinearRing linearRing = new LinearRing(new CoordinateArraySequence(coordinates), geometryFactory);
        Polygon polygon = new Polygon(linearRing, null, geometryFactory);

        List<Waypoint> insideBoundary = new ArrayList<>();
        for (Waypoint waypoint : allWaypoints) {
            Point point = geometryFactory.createPoint(new Coordinate(waypoint.getLongitude(), waypoint.getLatitude()));
            if (polygon.contains(point)) {
                insideBoundary.add(waypoint);
            }
        }

        log.debug("Filtered {} waypoints from {} total within boundary.", insideBoundary.size(), allWaypoints.size());
        return insideBoundary;
    }

    /**
     * @deprecated Use {@link #filterWaypoints(List, double[][])} with NavDataLoader instead.
     */
    @Deprecated
    public static List<Waypoint> loadAndFilterWaypoints(String filePath, double[][] boundary) {
        List<Waypoint> waypoints = new ArrayList<>();

        try (CSVReader reader = new CSVReader(new FileReader(filePath))) {
            String[] line;
            reader.readNext(); // Skip header
            while ((line = reader.readNext()) != null) {
                try {
                    String fixId = line[1];
                    double latitude = Double.parseDouble(line[4]);
                    double longitude = Double.parseDouble(line[5]);
                    String type = line[8];
                    Waypoint w = new Waypoint(fixId, longitude, latitude);
                    w.setType(type);
                    waypoints.add(w);
                } catch (NumberFormatException | ArrayIndexOutOfBoundsException e) {
                    log.warn("Skipping malformed CSV line: {}", String.join(",", line));
                }
            }
        } catch (IOException | CsvValidationException e) {
            log.error("Failed to load waypoints from CSV: {}", e.getMessage());
        }

        Coordinate[] coordinates = convertBoundaryToCoordinates(boundary);
        GeometryFactory geometryFactory = new GeometryFactory();
        LinearRing linearRing = new LinearRing(new CoordinateArraySequence(coordinates), geometryFactory);
        Polygon polygon = new Polygon(linearRing, null, geometryFactory);

        List<Waypoint> insideBoundary = new ArrayList<>();
        for (Waypoint waypoint : waypoints) {
            Point point = geometryFactory.createPoint(new Coordinate(waypoint.getLongitude(), waypoint.getLatitude()));
            if (polygon.contains(point)) {
                insideBoundary.add(waypoint);
            }
        }

        return insideBoundary;
    }

    public static Coordinate[] convertBoundaryToCoordinates(double[][] boundary) {
        int n = boundary.length;
        Coordinate[] coordinates = new Coordinate[n + 1]; // +1 to close the polygon

        for (int i = 0; i < n; i++) {
            coordinates[i] = new Coordinate(boundary[i][1], boundary[i][0]); // lon, lat
        }

        coordinates[n] = new Coordinate(boundary[0][1], boundary[0][0]);
        return coordinates;
    }
}
