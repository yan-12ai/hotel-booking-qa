package com.hotelqa;

import java.math.BigDecimal;
import java.sql.Connection;
import java.sql.Date;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.time.Clock;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/** Searching, booking and cancelling, all against MySQL. */
public class BookingService {
    private final Database db;
    private final Clock clock;

    public BookingService(Database db, Clock clock) {
        this.db = db;
        this.clock = clock;
    }

    public List<Map<String, Object>> search(LocalDate in, LocalDate out, int guests) throws SQLException {
        Validation.stay(in, out, guests, LocalDate.now(clock));
        // Two stays overlap when each one starts before the other ends.
        // Check-out day is free, so another guest can arrive that day.
        String sql = """
                SELECT r.id, r.name, r.capacity, r.base_rate FROM rooms r
                WHERE r.capacity >= ? AND NOT EXISTS (
                  SELECT 1 FROM bookings b WHERE b.room_id = r.id AND b.status = 'CONFIRMED'
                    AND b.check_in < ? AND b.check_out > ?)
                ORDER BY r.base_rate, r.id""";
        try (Connection c = db.connect(); PreparedStatement ps = c.prepareStatement(sql)) {
            ps.setInt(1, guests);
            ps.setDate(2, Date.valueOf(out));
            ps.setDate(3, Date.valueOf(in));
            List<Integer> occupancy = occupancy(c, in, out);
            List<Map<String, Object>> rooms = new ArrayList<>();
            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next()) {
                    Map<String, Object> room = new LinkedHashMap<>();
                    room.put("id", rs.getInt("id"));
                    room.put("name", rs.getString("name"));
                    room.put("capacity", rs.getInt("capacity"));
                    room.put("totalPrice", Pricing.stay(rs.getBigDecimal("base_rate"), in, occupancy));
                    rooms.add(room);
                }
            }
            return rooms;
        }
    }

    public Map<String, Object> book(int roomId, String name, String email, int guests,
                                    LocalDate in, LocalDate out, BigDecimal expectedPrice) throws SQLException {
        Validation.stay(in, out, guests, LocalDate.now(clock));
        Validation.guest(name, email);
        try (Connection c = db.connect()) {
            c.setTransactionIsolation(Connection.TRANSACTION_READ_COMMITTED);
            c.setAutoCommit(false);
            try {
                int id = insertBooking(c, roomId, name.trim(), email, guests, in, out, expectedPrice);
                c.commit();
                return find(id);
            } catch (SQLException | RuntimeException e) {
                c.rollback();
                throw e;
            }
        }
    }

    private int insertBooking(Connection c, int roomId, String name, String email, int guests,
                              LocalDate in, LocalDate out, BigDecimal expectedPrice) throws SQLException {
        BigDecimal baseRate;
        // FOR UPDATE locks the room, so a second request for it waits here
        // until this booking is saved. That is what stops double bookings.
        try (PreparedStatement ps = c.prepareStatement(
                "SELECT capacity, base_rate FROM rooms WHERE id = ? FOR UPDATE")) {
            ps.setInt(1, roomId);
            try (ResultSet rs = ps.executeQuery()) {
                if (!rs.next()) throw new ApiException(404, "Room not found");
                if (guests > rs.getInt("capacity")) {
                    throw new ApiException(400, "Too many guests for this room");
                }
                baseRate = rs.getBigDecimal("base_rate");
            }
        }
        try (PreparedStatement ps = c.prepareStatement("""
                SELECT COUNT(*) FROM bookings WHERE room_id = ? AND status = 'CONFIRMED'
                  AND check_in < ? AND check_out > ?""")) {
            ps.setInt(1, roomId);
            ps.setDate(2, Date.valueOf(out));
            ps.setDate(3, Date.valueOf(in));
            try (ResultSet rs = ps.executeQuery()) {
                rs.next();
                if (rs.getInt(1) > 0) throw new ApiException(409, "Room is already booked for these dates");
            }
        }
        BigDecimal total = Pricing.stay(baseRate, in, occupancy(c, in, out));
        // The hotel may have filled up since the guest searched. Never charge a price they did not see.
        if (expectedPrice != null && expectedPrice.compareTo(total) != 0) {
            throw new ApiException(409, "The price is now ₹" + total + ". Please search again");
        }
        try (PreparedStatement ps = c.prepareStatement("""
                INSERT INTO bookings (room_id, guest_name, email, guests, check_in, check_out, total_price)
                VALUES (?, ?, ?, ?, ?, ?, ?)""", Statement.RETURN_GENERATED_KEYS)) {
            ps.setInt(1, roomId);
            ps.setString(2, name);
            ps.setString(3, email);
            ps.setInt(4, guests);
            ps.setDate(5, Date.valueOf(in));
            ps.setDate(6, Date.valueOf(out));
            ps.setBigDecimal(7, total);
            ps.executeUpdate();
            try (ResultSet keys = ps.getGeneratedKeys()) {
                keys.next();
                return keys.getInt(1);
            }
        }
    }

    public Map<String, Object> find(int id) throws SQLException {
        try (Connection c = db.connect(); PreparedStatement ps = c.prepareStatement("""
                SELECT b.*, r.name AS room FROM bookings b
                JOIN rooms r ON r.id = b.room_id WHERE b.id = ?""")) {
            ps.setInt(1, id);
            try (ResultSet rs = ps.executeQuery()) {
                if (!rs.next()) throw new ApiException(404, "Booking not found");
                Map<String, Object> booking = new LinkedHashMap<>();
                booking.put("id", rs.getInt("id"));
                booking.put("room", rs.getString("room"));
                booking.put("guestName", rs.getString("guest_name"));
                booking.put("email", rs.getString("email"));
                booking.put("guests", rs.getInt("guests"));
                booking.put("checkIn", rs.getDate("check_in").toString());
                booking.put("checkOut", rs.getDate("check_out").toString());
                booking.put("totalPrice", rs.getBigDecimal("total_price"));
                booking.put("status", rs.getString("status"));
                return booking;
            }
        }
    }

    public Map<String, Object> cancel(int id) throws SQLException {
        try (Connection c = db.connect(); PreparedStatement ps = c.prepareStatement(
                "UPDATE bookings SET status = 'CANCELLED' WHERE id = ? AND status = 'CONFIRMED'")) {
            ps.setInt(1, id);
            if (ps.executeUpdate() == 0) {
                find(id); // 404 if it does not exist
                throw new ApiException(409, "Booking is already cancelled");
            }
        }
        return find(id);
    }

    /** % of rooms booked on each night of the stay. */
    private List<Integer> occupancy(Connection c, LocalDate in, LocalDate out) throws SQLException {
        List<Integer> result = new ArrayList<>();
        try (PreparedStatement ps = c.prepareStatement("""
                SELECT (SELECT COUNT(*) FROM bookings
                        WHERE status = 'CONFIRMED' AND check_in <= ? AND check_out > ?) * 100
                       DIV (SELECT COUNT(*) FROM rooms)""")) {
            for (LocalDate night = in; night.isBefore(out); night = night.plusDays(1)) {
                ps.setDate(1, Date.valueOf(night));
                ps.setDate(2, Date.valueOf(night));
                try (ResultSet rs = ps.executeQuery()) {
                    rs.next();
                    result.add(rs.getInt(1));
                }
            }
        }
        return result;
    }
}
