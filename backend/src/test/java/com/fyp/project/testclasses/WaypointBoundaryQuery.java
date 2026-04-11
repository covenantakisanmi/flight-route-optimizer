package com.fyp.project.testclasses;

import com.opencsv.CSVReader;
import com.opencsv.exceptions.CsvValidationException;
import org.locationtech.jts.geom.Coordinate;
import org.locationtech.jts.geom.GeometryFactory;
import org.locationtech.jts.geom.LinearRing;
import org.locationtech.jts.geom.Point;
import org.locationtech.jts.geom.Polygon;
import org.locationtech.jts.geom.impl.CoordinateArraySequence;

import java.io.FileReader;
import java.io.IOException;
import java.util.ArrayList;
import java.util.List;

public class WaypointBoundaryQuery {

    public static void main(String[] args) {
        String csvFile = "C:\\Users\\NoName\\Documents\\WAYPONTS.csv";
        List<Waypoint> waypoints = new ArrayList<>();

        try (CSVReader reader = new CSVReader(new FileReader(csvFile))) {
            String[] line;
            reader.readNext(); // Skip header
            while ((line = reader.readNext()) != null) {
                try {
                    String fixId = line[1]; // Adjust index if needed
                    double latitude = Double.parseDouble(line[4]); // Adjust index if needed
                    double longitude = Double.parseDouble(line[5]); // Adjust index if needed
                    waypoints.add(new Waypoint(fixId, longitude, latitude));
                } catch (NumberFormatException e) {
                    System.err.println("Skipping line due to invalid number format: " + String.join(",", line));
                } catch (ArrayIndexOutOfBoundsException e) {
                    System.err.println("Skipping line due to missing data: " + String.join(",", line));
                }
            }
        } catch (IOException | CsvValidationException e) {
            e.printStackTrace();
        }

        // Define the boundary points
        Coordinate[] coordinates = new Coordinate[]{
                new Coordinate(-97.0376947, 32.8972331),
                new Coordinate(-96.4790917357414, 32.22256032060366),
                new Coordinate(-73.75876434250529, 40.76396640288289),
                new Coordinate(-73.7786922, 40.6399281),
                new Coordinate(-97.0376947, 32.8972331) // Closing the polygon
        };

        GeometryFactory geometryFactory = new GeometryFactory();
        LinearRing linearRing = new LinearRing(new CoordinateArraySequence(coordinates), geometryFactory);
        Polygon polygon = new Polygon(linearRing, null, geometryFactory);

        // Find waypoints inside the polygon
        List<Waypoint> waypointsInsideBoundary = new ArrayList<>();
        for (Waypoint waypoint : waypoints) {
            Point point = geometryFactory.createPoint(new Coordinate(waypoint.getLongitude(), waypoint.getLatitude()));
            if (polygon.contains(point)) {
                waypointsInsideBoundary.add(waypoint);
            }
        }

        // Print waypoints inside the boundary
        for (Waypoint waypoint : waypointsInsideBoundary) {
            System.out.println(waypoint);
        }
    }

    static class Waypoint {
        private String id;
        private double longitude;
        private double latitude;

        public Waypoint(String id, double longitude, double latitude) {
            this.id = id;
            this.longitude = longitude;
            this.latitude = latitude;
        }

        public String getId() {
            return id;
        }

        public double getLongitude() {
            return longitude;
        }

        public double getLatitude() {
            return latitude;
        }

        @Override
        public String toString() {
            return "Waypoint{id='" + id + "', longitude=" + longitude + ", latitude=" + latitude + "}";
        }
    }
}
