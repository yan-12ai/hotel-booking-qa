package com.hotelqa.db;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

import com.hotelqa.support.AppTest;
import java.math.BigDecimal;
import java.sql.Connection;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.concurrent.Callable;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

/** Goes past the API and checks the MySQL tables directly. */
@Tag("db")
class DatabaseTest extends AppTest {

    @Test
    @DisplayName("TC-21 A booking is saved in the bookings table with the right values")
    void bookingIsSaved() throws Exception {
        post("/api/bookings", booking(5, "2027-01-15", "2027-01-17"));
        try (Connection c = DB.connect(); Statement s = c.createStatement();
             ResultSet rs = s.executeQuery("""
                     SELECT r.name, b.guest_name, DATEDIFF(b.check_out, b.check_in) AS nights,
                            b.total_price, b.status
                     FROM bookings b JOIN rooms r ON r.id = b.room_id""")) {
            rs.next();
            assertEquals("Deluxe 201", rs.getString("name"));
            assertEquals("Asha Rao", rs.getString("guest_name"));
            assertEquals(2, rs.getInt("nights"));
            // Friday and Saturday, empty hotel: 2 x 3500 x 1.20 x 0.90
            assertEquals(new BigDecimal("7560.00"), rs.getBigDecimal("total_price"));
            assertEquals("CONFIRMED", rs.getString("status"));
        }
    }

    @Test
    @DisplayName("TC-22 Rejected bookings leave no row behind")
    void rejectedBookingsNotSaved() throws Exception {
        post("/api/bookings", booking(1, "2027-01-11", "2027-01-13"));
        post("/api/bookings", booking(1, "2027-01-12", "2027-01-14")); // overlap
        post("/api/bookings", booking(99, "2027-01-11", "2027-01-13")); // no such room
        assertEquals(1, count("SELECT COUNT(*) FROM bookings"));
    }

    @Test
    @DisplayName("TC-23 Of 8 people booking the same room at once, exactly 1 succeeds")
    void noDoubleBooking() throws Exception {
        ExecutorService pool = Executors.newFixedThreadPool(8);
        try {
            Callable<Integer> request = () -> post("/api/bookings", booking(1, "2027-01-11", "2027-01-13")).status();
            List<Integer> statuses = new ArrayList<>();
            for (Future<Integer> f : pool.invokeAll(Collections.nCopies(8, request))) statuses.add(f.get());
            assertEquals(1, Collections.frequency(statuses, 201), statuses.toString());
            assertEquals(7, Collections.frequency(statuses, 409), statuses.toString());
        } finally {
            pool.shutdown();
        }
        assertEquals(1, count("SELECT COUNT(*) FROM bookings"));
    }

    @ParameterizedTest
    @DisplayName("TC-24 Table constraints refuse bad rows")
    @ValueSource(strings = {
        "(99, 'A', 'a@x.com', 1, '2027-01-11', '2027-01-12', 100, 'CONFIRMED')", // no such room
        "(1, 'A', 'a@x.com', 1, '2027-01-12', '2027-01-12', 100, 'CONFIRMED')",  // zero nights
        "(1, 'A', 'a@x.com', 0, '2027-01-11', '2027-01-12', 100, 'CONFIRMED')",  // zero guests
        "(1, NULL, 'a@x.com', 1, '2027-01-11', '2027-01-12', 100, 'CONFIRMED')", // no name
        "(1, 'A', 'a@x.com', 1, '2027-01-11', '2027-01-12', 100, 'PENDING')"     // unknown status
    })
    void constraints(String values) throws Exception {
        try (Connection c = DB.connect(); Statement s = c.createStatement()) {
            assertThrows(SQLException.class, () -> s.executeUpdate(
                    "INSERT INTO bookings (room_id, guest_name, email, guests, check_in, check_out, "
                    + "total_price, status) VALUES " + values));
        }
    }

    private static int count(String sql) throws SQLException {
        try (Connection c = DB.connect(); Statement s = c.createStatement(); ResultSet rs = s.executeQuery(sql)) {
            rs.next();
            return rs.getInt(1);
        }
    }
}
