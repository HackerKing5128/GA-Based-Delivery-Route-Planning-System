package planner.demo;

import com.sun.net.httpserver.HttpExchange;
import com.sun.net.httpserver.HttpServer;
import planner.app.RouteRun;
import planner.ga.Settings;
import java.io.IOException;
import java.net.*;
import java.nio.charset.StandardCharsets;
import java.nio.file.*;
import java.util.*;
import java.util.stream.Collectors;

public final class DemoServer {
    private static final Path EXAMPLES = Path.of("examples");
    private static final Path WEB = Path.of("demo");
    private static final Settings DEFAULTS = Settings.DEFAULT;

    public static void main(String[] args) throws IOException {
        int port = args.length == 0 ? 8080 : Integer.parseInt(args[0]);
        if (!Files.isRegularFile(WEB.resolve("index.html")) || !Files.isDirectory(EXAMPLES)) {
            throw new IOException("Start the demo from the project root.");
        }
        var server = HttpServer.create(new InetSocketAddress("127.0.0.1", port), 0);
        server.createContext("/", DemoServer::handle);
        server.start();
        System.out.println("Route demo: http://127.0.0.1:" + server.getAddress().getPort());
    }

    private static void handle(HttpExchange exchange) throws IOException {
        try (exchange) {
            try {
                if (!exchange.getRequestMethod().equals("GET")) {
                    exchange.getResponseHeaders().set("Allow", "GET");
                    send(exchange, 405, "text/plain", "Use GET.");
                    return;
                }
                String path = exchange.getRequestURI().getPath();
                switch (path) {
                    case "/" -> asset(exchange, "index.html", "text/html");
                    case "/app.js" -> asset(exchange, "app.js", "text/javascript");
                    case "/style.css" -> asset(exchange, "style.css", "text/css");
                    case "/api/examples" -> send(exchange, 200, "application/json",
                            exampleNames().stream().map(DemoServer::quote).collect(Collectors.joining(",", "[", "]")));
                    case "/api/run" -> run(exchange);
                    default -> send(exchange, 404, "text/plain", "Page not found.");
                }
            } catch (IllegalArgumentException e) {
                send(exchange, 400, "text/plain", e.getMessage());
            } catch (IOException e) {
                System.err.println(e.getMessage());
                send(exchange, 500, "text/plain", "Could not read the demo files.");
            }
        }
    }

    private static List<String> exampleNames() throws IOException {
        try (var files = Files.list(EXAMPLES)) {
            return files.filter(p -> Files.isRegularFile(p, LinkOption.NOFOLLOW_LINKS))
                    .map(p -> p.getFileName().toString()).filter(name -> name.endsWith(".txt")).sorted().toList();
        }
    }

    private static void run(HttpExchange exchange) throws IOException {
        Map<String, String> query = new HashMap<>();
        String raw = exchange.getRequestURI().getRawQuery();
        if (raw != null) {
            for (String pair : raw.split("&")) {
                String[] parts = pair.split("=", 2);
                if (parts.length == 2) query.put(parts[0], URLDecoder.decode(parts[1], StandardCharsets.UTF_8));
            }
        }
        String file = query.get("file");
        if (file == null || !exampleNames().contains(file)) throw new IllegalArgumentException("Choose an example file.");
        long seed = Long.parseLong(query.getOrDefault("seed", "42"));
        Settings settings = new Settings(
                Integer.parseInt(query.getOrDefault("population", String.valueOf(DEFAULTS.population()))),
                Integer.parseInt(query.getOrDefault("generations", String.valueOf(DEFAULTS.generations()))),
                Double.parseDouble(query.getOrDefault("crossover", String.valueOf(DEFAULTS.crossover()))),
                Double.parseDouble(query.getOrDefault("mutation", String.valueOf(DEFAULTS.mutation()))),
                Integer.parseInt(query.getOrDefault("tournament", String.valueOf(DEFAULTS.tournament()))),
                Integer.parseInt(query.getOrDefault("elites", String.valueOf(DEFAULTS.elites()))));
        if (settings.population() > 500 || settings.generations() > 2000) {
            throw new IllegalArgumentException("The demo supports up to 500 candidates and 2000 generations.");
        }
        try (var reader = Files.newBufferedReader(EXAMPLES.resolve(file))) {
            RouteRun report = RouteRun.execute(reader, settings, seed);
            var points = report.locations().stream()
                    .map(p -> "[" + quote(p.id()) + "," + p.x() + "," + p.y() + "]")
                    .collect(Collectors.joining(",", "[", "]"));
            String json = """
                    {"file":%s,"seed":%s,"points":%s,"baseline":%s,"order":%s,
                     "initial":%s,"distance":%s,"improvement":%s,"valid":%s,"millis":%s,"history":%s,
                     "population":%d,"generations":%d,"crossover":%s,"mutation":%s,"tournament":%d,"elites":%d}
                    """.formatted(quote(file), quote(Long.toString(seed)), points, report.baseline(), report.best().order(),
                    report.initial(), report.best().distance(), report.improvement(), report.valid(), report.millis(),
                    report.best().bestByGeneration(), settings.population(), settings.generations(), settings.crossover(),
                    settings.mutation(), settings.tournament(), settings.elites());
            send(exchange, 200, "application/json", json);
        }
    }

    private static String quote(String value) {
        var escaped = new StringBuilder("\"");
        for (char c : value.toCharArray()) {
            if (c == '"' || c == '\\') escaped.append('\\').append(c);
            else if (c < 32) escaped.append("\\u%04x".formatted((int)c));
            else escaped.append(c);
        }
        return escaped.append('"').toString();
    }

    private static void asset(HttpExchange exchange, String file, String type) throws IOException {
        send(exchange, 200, type, Files.readString(WEB.resolve(file)));
    }

    private static void send(HttpExchange exchange, int status, String type, String content) throws IOException {
        byte[] bytes = content.getBytes(StandardCharsets.UTF_8);
        exchange.getResponseHeaders().set("Content-Type", type + "; charset=utf-8");
        exchange.getResponseHeaders().set("Cache-Control", "no-store");
        exchange.sendResponseHeaders(status, bytes.length);
        exchange.getResponseBody().write(bytes);
    }
}
