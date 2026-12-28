package com.hotelqa.api;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.fasterxml.jackson.databind.JsonNode;
import com.hotelqa.support.AppTest;
import java.util.Map;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.ValueSource;

@Tag("api")
class BookingApiTest extends AppTest {

    @ParameterizedTest(name = "{0} guests: {1} rooms")
    @DisplayName("TC-12 Search only returns rooms big enough")
    @CsvSource({"1, 10", "2, 10", "3, 5", "4, 2", "5, 0"})
    void searchByCapacity(int guests, int rooms) throws Exception {
        Response r = search("2027-01-11", "2027-01-13", guests);
        assertEquals(200, r.status());
        assertEquals(rooms, r.body().size());
    }

    @Test
    @DisplayName("TC-13 A booking is created and can be read back")
    void createAndRead() throws Exception {
        Response created = post("/api/bookings", booking(1, "2027-01-11", "2027-01-13"));
        assertEquals(201, created.status());
        assertEquals("CONFIRMED", created.body().get("status").asText());
        // empty hotel: 2 nights x 2000 x 0.90
        assertEquals(3600.0, created.body().get("totalPrice").asDouble());
        assertEquals(created.body(), get("/api/bookings/" + created.body().get("id")).body());
    }

    @ParameterizedTest(name = "{0} to {1}: {2}")
    @DisplayName("TC-14 Overlapping dates against a booking for 11 to 14 January")
    @CsvSource({
        "2027-01-11, 2027-01-14, 409", // same dates
        "2027-01-10, 2027-01-12, 409", // overlaps the start
        "2027-01-13, 2027-01-15, 409", // overlaps the end
        "2027-01-12, 2027-01-13, 409", // inside
        "2027-01-10, 2027-01-15, 409", // around
        "2027-01-09, 2027-01-11, 201", // leaves on arrival day
        "2027-01-14, 2027-01-16, 201"  // arrives on leaving day
    })
    void overlaps(String in, String out, int status) throws Exception {
        post("/api/bookings", booking(1, "2027-01-11", "2027-01-14"));
        assertEquals(status, post("/api/bookings", booking(1, in, out)).status());
    }

    @Test
    @DisplayName("TC-15 A booked room is hidden from search and returns after cancelling")
    void cancelFreesRoom() throws Exception {
        int id = post("/api/bookings", booking(1, "2027-01-11", "2027-01-13")).body().get("id").asInt();
        assertFalse(hasRoom(search("2027-01-11", "2027-01-13", 2).body(), 1));

        Response cancelled = post("/api/bookings/" + id + "/cancel", "");
        assertEquals("CANCELLED", cancelled.body().get("status").asText());
        assertTrue(hasRoom(search("2027-01-11", "2027-01-13", 2).body(), 1));
        assertEquals(409, post("/api/bookings/" + id + "/cancel", "").status());
    }

    @ParameterizedTest(name = "{0} = \"{1}\"")
    @DisplayName("TC-16 Invalid booking fields return 400")
    @CsvSource({
        "guestName, ''", "email, not-an-email", "guests, 0", "guests, 3", "guests, two",
        "roomId, abc", "checkIn, 11-01-2027", "checkIn, 2027-02-30", "checkOut, 2027-01-11",
        "checkIn, 2027-01-03"
    })
    void invalidFields(String field, String value) throws Exception {
        Map<String, Object> body = booking(1, "2027-01-11", "2027-01-13");
        body.put(field, value);
        Response r = post("/api/bookings", body);
        assertEquals(400, r.status());
        assertFalse(r.body().get("error").asText().isBlank());
    }

    @ParameterizedTest
    @DisplayName("TC-17 Missing fields return 400")
    @ValueSource(strings = {"roomId", "guestName", "email", "guests", "checkIn", "checkOut"})
    void missingFields(String field) throws Exception {
        Map<String, Object> body = booking(1, "2027-01-11", "2027-01-13");
        body.remove(field);
        assertEquals(400, post("/api/bookings", body).status());
    }

    @Test
    @DisplayName("TC-18 Broken JSON returns 400, unknown room, booking or path returns 404")
    void errors() throws Exception {
        assertEquals(400, post("/api/bookings", "{oops").status());
        assertEquals(400, post("/api/bookings", "").status());
        assertEquals(404, post("/api/bookings", booking(99, "2027-01-11", "2027-01-13")).status());
        assertEquals(404, get("/api/bookings/999").status());
        assertEquals(404, post("/api/bookings/999/cancel", "").status());
        assertEquals(404, get("/api/nothing").status());
        assertEquals(404, get("/%2e%2e/%2e%2e/pom.xml").status()); // files outside the page stay private
    }

    @Test
    @DisplayName("TC-19 Price rises once the hotel is 40% and 80% full")
    void priceFollowsOccupancy() throws Exception {
        assertEquals(7200.0, suitePrice()); // 0 of 10 rooms booked
        for (int room = 1; room <= 4; room++) post("/api/bookings", booking(room, "2027-01-11", "2027-01-12"));
        assertEquals(8000.0, suitePrice()); // 4 of 10
        for (int room = 5; room <= 8; room++) post("/api/bookings", booking(room, "2027-01-11", "2027-01-12"));
        assertEquals(10000.0, suitePrice()); // 8 of 10
    }

    @Test
    @DisplayName("TC-20 SQL in a name is stored as plain text")
    void sqlInjection() throws Exception {
        String name = "x'); DROP TABLE bookings; --";
        Map<String, Object> body = booking(1, "2027-01-11", "2027-01-13");
        body.put("guestName", name);
        Response r = post("/api/bookings", body);
        assertEquals(201, r.status());
        assertEquals(name, get("/api/bookings/" + r.body().get("id")).body().get("guestName").asText());
    }

    @Test
    @DisplayName("TC-31 A booking is refused if the price has changed since the search (BUG-01)")
    void priceChanged() throws Exception {
        Map<String, Object> suite = booking(10, "2027-01-11", "2027-01-12");
        suite.put("expectedPrice", suitePrice()); // 7200 in an empty hotel
        for (int room = 1; room <= 4; room++) post("/api/bookings", booking(room, "2027-01-11", "2027-01-12"));

        Response refused = post("/api/bookings", suite);
        assertEquals(409, refused.status());
        assertTrue(refused.body().get("error").asText().contains("8000.00"));

        suite.put("expectedPrice", 8000);
        assertEquals(201, post("/api/bookings", suite).status());
    }

    @Test
    @DisplayName("TC-33 A year MySQL cannot store returns 400 (BUG-03)")
    void yearTooLarge() throws Exception {
        assertEquals(400, search("%2B12000-01-01", "%2B12000-01-02", 1).status());
    }

    private Response search(String in, String out, int guests) throws Exception {
        return get("/api/rooms?checkIn=" + in + "&checkOut=" + out + "&guests=" + guests);
    }

    private double suitePrice() throws Exception {
        for (JsonNode room : search("2027-01-11", "2027-01-12", 2).body()) {
            if (room.get("id").asInt() == 10) return room.get("totalPrice").asDouble();
        }
        throw new AssertionError("Suite not found");
    }

    private static boolean hasRoom(JsonNode rooms, int id) {
        for (JsonNode room : rooms) if (room.get("id").asInt() == id) return true;
        return false;
    }
}
