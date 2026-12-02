package planner.app;

import planner.ga.Settings;
import planner.model.*;
import java.io.*;
import java.nio.charset.StandardCharsets;
import java.nio.file.*;
import java.util.*;

public final class Main {
    private static final String USAGE =
            "Usage: planner.app.Main FILE|- [seed [population generations crossover mutation tournament elites]]";

    public static void main(String[] args) {
        if (args.length == 1 && args[0].equals("--help")) {
            System.out.println(USAGE);
            return;
        }
        try {
            run(args);
        } catch (IllegalArgumentException | IOException e) {
            System.err.println("Input error: " + e.getMessage());
            System.exit(2);
        }
    }

    private static void run(String[] args) throws IOException {
        if (args.length != 1 && args.length != 2 && args.length != 8) {
            throw new IllegalArgumentException(USAGE);
        }
        long seed = args.length > 1 ? Long.parseLong(args[1]) : 42L;
        Settings settings = Settings.DEFAULT;
        if (args.length == 8) {
            settings = new Settings(Integer.parseInt(args[2]), Integer.parseInt(args[3]),
                    Double.parseDouble(args[4]), Double.parseDouble(args[5]),
                    Integer.parseInt(args[6]), Integer.parseInt(args[7]));
        }
        RouteRun run;
        try (var reader = args[0].equals("-")
                ? new BufferedReader(new InputStreamReader(System.in, StandardCharsets.UTF_8))
                : Files.newBufferedReader(Path.of(args[0]))) {
            run = RouteRun.execute(reader, settings, seed);
        }
        var baseline = run.baseline();
        var result = run.best();
        System.out.printf("Deliveries %d, seed %d, %s%n", baseline.size(), seed, settings);
        printRoute("Input order", run.matrix(), baseline, run.initial());
        printRoute("GA best", run.matrix(), result.order(), result.distance());
        if (run.improvement() == null) {
            System.out.println("Improvement N/A (zero baseline)");
        } else {
            System.out.printf(Locale.ROOT, "Improvement %.2f%%%n", run.improvement());
        }
        System.out.printf(Locale.ROOT, "GA time %.3f ms%n", run.millis());
        System.out.println("GA route valid: " + run.valid());
        System.out.println("Convergence (best-so-far distance at generation 0 and each decrease):");
        List<Double> history = result.bestByGeneration();
        for (int i = 0; i < history.size(); i++) {
            if (i == 0 || history.get(i) < history.get(i - 1)) {
                System.out.printf(Locale.ROOT, "  %d  %.6f%n", i, history.get(i));
            }
        }
        System.out.println("Final generation evaluated: " + (history.size() - 1));
    }

    private static void printRoute(String name, DistanceMatrix matrix, List<Integer> order, double cost) {
        var labels = new StringJoiner(" -> ");
        labels.add(matrix.id(0));
        for (int index : order) labels.add(matrix.id(index));
        labels.add(matrix.id(0));
        System.out.printf(Locale.ROOT, "%s: %s%nDistance %.6f units%n", name, labels, cost);
    }
}
