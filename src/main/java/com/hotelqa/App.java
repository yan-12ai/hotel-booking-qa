package com.hotelqa;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.sun.net.httpserver.HttpExchange;
import com.sun.net.httpserver.HttpServer;
import java.io.IOException;
import java.math.BigDecimal;
import java.net.InetSocketAddress;
import java.net.URLDecoder;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Clock;
import java.time.LocalDate;
import java.time.format.DateTimeParseException;
import java.util.HashMap;
import java.util.Map;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

/** Small web server: the REST API under /api and the Angular page at /. */
public class App {
    private static final ObjectMapper JSON = new ObjectMapper();
    private static final Path WEB = Path.of("frontend/dist");
    private final HttpServer server;
    private final ExecutorService threads = Executors.newFixedThreadPool(8);
    private final BookingService service;

    public App(int port, BookingService service) throws IOException {
        this.service = service;
        server = HttpServer.create(new InetSocketAddress("localhost", port), 0);
        server.setExecutor(threads);
        server.createContext("/api/", this::api);
        server.createContext("/", this::page);
        server.start();
    }

    public int port() {
        return server.getAddress().getPort();
    }

    public void stop() {
        server.stop(0);
        threads.shutdownNow();
    }

    private void api(HttpExchange ex) throws IOException {
        try {
            String route = ex.getRequestMethod() + " " + ex.getRequestURI().getPath();
            if (route.equals("GET /api/rooms")) {
                Map<String, String> q = query(ex);
                send(ex, 200, service.search(date(q.get("checkIn"), "checkIn"),
                        date(q.get("checkOut"), "checkOut"), number(q.get("guests"), "guests")));
            } else if (route.equals("POST /api/bookings")) {
                JsonNode b = JSON.readTree(ex.getRequestBody());
                send(ex, 201, service.book(number(text(b, "roomId"), "roomId"), text(b, "guestName"),
                        text(b, "email"), number(text(b, "guests"), "guests"),
                        date(text(b, "checkIn"), "checkIn"), date(text(b, "checkOut"), "checkOut"),
                        price(text(b, "expectedPrice"))));
            } else if (route.matches("GET /api/bookings/\\d{1,9}")) {
                send(ex, 200, service.find(Integer.parseInt(route.split("/")[3])));
            } else if (route.matches("POST /api/bookings/\\d{1,9}/cancel")) {
                send(ex, 200, service.cancel(Integer.parseInt(route.split("/")[3])));
            } else {
                throw new ApiException(404, "Not found");
            }
        } catch (ApiException e) {
            send(ex, e.status, Map.of("error", e.getMessage()));
        } catch (JsonProcessingException e) {
            send(ex, 400, Map.of("error", "Body is not valid JSON"));
        } catch (Exception e) {
            e.printStackTrace();
            send(ex, 500, Map.of("error", "Something went wrong"));
        }
    }

    /** Sends the files that "npm run build" puts in frontend/dist. */
    private void page(HttpExchange ex) throws IOException {
        String path = ex.getRequestURI().getPath();
        Path file = WEB.resolve(path.equals("/") ? "index.html" : path.substring(1)).normalize();
        if (!file.startsWith(WEB) || !Files.isRegularFile(file)) { // startsWith blocks ../ in the address
            send(ex, 404, Map.of("error", path.equals("/") ? "Build the page first: see README" : "Not found"));
            return;
        }
        String name = file.toString();
        String type = name.endsWith(".js") ? "text/javascript" : name.endsWith(".css") ? "text/css" : "text/html";
        respond(ex, 200, type + "; charset=utf-8", Files.readAllBytes(file));
    }

    private static Map<String, String> query(HttpExchange ex) {
        Map<String, String> result = new HashMap<>();
        String raw = ex.getRequestURI().getRawQuery();
        if (raw == null) return result;
        for (String pair : raw.split("&")) {
            String[] kv = pair.split("=", 2);
            result.put(kv[0], kv.length == 2 ? URLDecoder.decode(kv[1], StandardCharsets.UTF_8) : "");
        }
        return result;
    }

    private static String text(JsonNode body, String field) {
        return body.hasNonNull(field) ? body.get(field).asText() : null;
    }

    private static LocalDate date(String value, String field) {
        try {
            // LocalDate also accepts years like +12000, which MySQL cannot store
            if (value != null && value.length() == 10) return LocalDate.parse(value);
        } catch (DateTimeParseException ignored) {
            // falls through to the 400 below
        }
        throw new ApiException(400, field + " must be a date like 2027-01-31");
    }

    /** Optional: the price the guest was shown. */
    private static BigDecimal price(String value) {
        try {
            return value == null ? null : new BigDecimal(value);
        } catch (NumberFormatException e) {
            throw new ApiException(400, "expectedPrice must be a number");
        }
    }

    private static int number(String value, String field) {
        try {
            return Integer.parseInt(value);
        } catch (NumberFormatException e) {
            throw new ApiException(400, field + " must be a whole number");
        }
    }

    private static void send(HttpExchange ex, int status, Object body) throws IOException {
        respond(ex, status, "application/json; charset=utf-8", JSON.writeValueAsBytes(body));
    }

    private static void respond(HttpExchange ex, int status, String type, byte[] body) throws IOException {
        ex.getResponseHeaders().set("Content-Type", type);
        ex.sendResponseHeaders(status, body.length);
        ex.getResponseBody().write(body);
        ex.close();
    }

    public static void main(String[] args) throws Exception {
        Database db = Database.fromEnv();
        if (args.length > 0 && args[0].equals("--reset")) db.reset();
        App app = new App(8080, new BookingService(db, Clock.systemDefaultZone()));
        System.out.println("Open http://localhost:" + app.port());
    }
}
