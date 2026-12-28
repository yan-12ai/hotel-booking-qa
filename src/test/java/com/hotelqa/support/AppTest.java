package com.hotelqa.support;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.hotelqa.App;
import com.hotelqa.BookingService;
import com.hotelqa.Database;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.HashMap;
import java.util.Map;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.BeforeEach;

/** Starts the real app on a free port. Every test begins with empty bookings. */
public abstract class AppTest {
    protected static final ObjectMapper JSON = new ObjectMapper();
    protected static final Database DB = Database.fromEnv();
    // "Today" is always Monday 4 Jan 2027, so expected prices never change
    private static final Clock CLOCK = Clock.fixed(Instant.parse("2027-01-04T06:00:00Z"), ZoneOffset.UTC);
    private static final HttpClient HTTP = HttpClient.newHttpClient();
    protected static String baseUrl;
    private static App app;

    @BeforeAll
    static void startApp() throws Exception {
        app = new App(0, new BookingService(DB, CLOCK));
        baseUrl = "http://localhost:" + app.port();
    }

    @AfterAll
    static void stopApp() {
        app.stop();
    }

    @BeforeEach
    void cleanData() throws Exception {
        DB.reset();
    }

    protected record Response(int status, JsonNode body) {}

    protected Response get(String path) throws Exception {
        return send(HttpRequest.newBuilder(URI.create(baseUrl + path)).GET());
    }

    protected Response post(String path, Object body) throws Exception {
        String json = body instanceof String s ? s : JSON.writeValueAsString(body);
        return send(HttpRequest.newBuilder(URI.create(baseUrl + path))
                .POST(HttpRequest.BodyPublishers.ofString(json)));
    }

    private Response send(HttpRequest.Builder request) throws Exception {
        HttpResponse<String> r = HTTP.send(request.build(), HttpResponse.BodyHandlers.ofString());
        return new Response(r.statusCode(), JSON.readTree(r.body()));
    }

    /** A valid booking request that a test can then change. */
    protected static Map<String, Object> booking(int roomId, String checkIn, String checkOut) {
        return new HashMap<>(Map.of("roomId", roomId, "guestName", "Asha Rao", "email", "asha@example.com",
                "guests", 2, "checkIn", checkIn, "checkOut", checkOut));
    }
}
