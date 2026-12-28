package com.hotelqa;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.DayOfWeek;
import java.time.LocalDate;
import java.util.List;

/** Price rules. No database here, so every rule can be unit tested. */
public final class Pricing {
    private static final BigDecimal WEEKEND = new BigDecimal("1.20");
    private static final BigDecimal QUIET = new BigDecimal("0.90");
    private static final BigDecimal BUSY = new BigDecimal("1.25");
    private static final BigDecimal LONG_STAY = new BigDecimal("0.90");
    static final int LONG_STAY_NIGHTS = 7;

    private Pricing() {}

    /** Price of one night. occupancy is the % of rooms already booked that night. */
    public static BigDecimal night(BigDecimal baseRate, LocalDate date, int occupancy) {
        if (occupancy < 0 || occupancy > 100) {
            throw new IllegalArgumentException("Occupancy must be 0 to 100");
        }
        BigDecimal price = baseRate;
        if (date.getDayOfWeek() == DayOfWeek.FRIDAY || date.getDayOfWeek() == DayOfWeek.SATURDAY) {
            price = price.multiply(WEEKEND);
        }
        if (occupancy < 40) {
            price = price.multiply(QUIET);
        } else if (occupancy >= 80) {
            price = price.multiply(BUSY);
        }
        return price.setScale(2, RoundingMode.HALF_UP);
    }

    /** Price of a stay. The list holds one occupancy value for each night. */
    public static BigDecimal stay(BigDecimal baseRate, LocalDate checkIn, List<Integer> occupancy) {
        BigDecimal total = BigDecimal.ZERO;
        for (int i = 0; i < occupancy.size(); i++) {
            total = total.add(night(baseRate, checkIn.plusDays(i), occupancy.get(i)));
        }
        if (occupancy.size() >= LONG_STAY_NIGHTS) {
            total = total.multiply(LONG_STAY);
        }
        return total.setScale(2, RoundingMode.HALF_UP);
    }
}
