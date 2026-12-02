package planner.app;

import planner.ga.GeneticAlgorithm;
import planner.ga.Settings;
import planner.model.*;
import java.io.*;
import java.util.*;

public record RouteRun(List<Location> locations, DistanceMatrix matrix, List<Integer> baseline,
                       double initial, GeneticAlgorithm.Result best, double millis) {
    public static RouteRun execute(BufferedReader reader, Settings settings, long seed) throws IOException {
        var locations = readLocations(reader);
        var matrix = new DistanceMatrix(locations);
        var baseline = matrix.inputOrder();
        double initial = matrix.cost(baseline);
        long start = System.nanoTime();
        var best = GeneticAlgorithm.optimize(matrix, settings, seed);
        double millis = (System.nanoTime() - start) / 1_000_000.0;
        return new RouteRun(locations, matrix, baseline, initial, best, millis);
    }

    public boolean valid() {
        return RouteValidator.isValid(best.order(), baseline.size());
    }

    public Double improvement() {
        return initial == 0 ? null : (initial - best.distance()) / initial * 100;
    }

    private static List<Location> readLocations(BufferedReader reader) throws IOException {
        var points = new ArrayList<Location>();
        String line;
        int number = 0;
        while ((line = reader.readLine()) != null) {
            number++;
            if (line.isBlank()) continue;
            String[] fields = line.strip().split("\\s+");
            if (fields.length != 3) throw new IllegalArgumentException("Expected ID X Y on line " + number);
            try {
                points.add(new Location(fields[0], Double.parseDouble(fields[1]), Double.parseDouble(fields[2])));
            } catch (IllegalArgumentException e) {
                throw new IllegalArgumentException("Line " + number + ": " + e.getMessage());
            }
        }
        return List.copyOf(points);
    }
}
