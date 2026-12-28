-- Data checks to run by hand after a test session.
-- 1, 2 and 4 should return no rows.

-- 1. Double bookings: two confirmed stays in one room that share a night
SELECT a.room_id, a.id AS booking_a, b.id AS booking_b
FROM bookings a
JOIN bookings b ON a.room_id = b.room_id AND a.id < b.id
WHERE a.status = 'CONFIRMED' AND b.status = 'CONFIRMED'
  AND a.check_in < b.check_out AND b.check_in < a.check_out;

-- 2. Bookings with more guests than the room holds
SELECT b.id, b.guests, r.capacity
FROM bookings b
JOIN rooms r ON r.id = b.room_id
WHERE b.guests > r.capacity;

-- 3. Revenue and nights sold per room, including rooms never booked
SELECT r.name,
       COUNT(b.id)                                       AS bookings,
       COALESCE(SUM(DATEDIFF(b.check_out, b.check_in)), 0) AS nights,
       COALESCE(SUM(b.total_price), 0)                   AS revenue
FROM rooms r
LEFT JOIN bookings b ON b.room_id = r.id AND b.status = 'CONFIRMED'
GROUP BY r.id, r.name
ORDER BY revenue DESC, r.name;

-- 4. Bookings whose average nightly price is outside what the rules allow
--    lowest: -10% quiet night, -10% long stay; highest: +20% weekend, +25% busy
SELECT b.id, b.total_price, r.base_rate
FROM bookings b
JOIN rooms r ON r.id = b.room_id
WHERE b.total_price / DATEDIFF(b.check_out, b.check_in)
      NOT BETWEEN r.base_rate * 0.81 - 0.01 AND r.base_rate * 1.50 + 0.01;
