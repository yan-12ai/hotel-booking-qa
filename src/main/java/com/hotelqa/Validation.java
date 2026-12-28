package com.hotelqa;

import java.time.LocalDate;
import java.time.temporal.ChronoUnit;

/** Input checks shared by search and booking. */
public final class Validation {
    static final int MAX_NIGHTS = 30;

    private Validation() {}

    public static void stay(LocalDate checkIn, LocalDate checkOut, int guests, LocalDate today) {
        if (checkIn.isBefore(today)) throw new ApiException(400, "Check-in date is in the past");
        if (!checkOut.isAfter(checkIn)) throw new ApiException(400, "Check-out must be after check-in");
        if (ChronoUnit.DAYS.between(checkIn, checkOut) > MAX_NIGHTS) {
            throw new ApiException(400, "A stay can be at most " + MAX_NIGHTS + " nights");
        }
        if (guests < 1) throw new ApiException(400, "At least 1 guest is required");
    }

    public static void guest(String name, String email) {
        if (name == null || name.isBlank() || name.trim().length() > 100) {
            throw new ApiException(400, "Name must be 1 to 100 characters");
        }
        if (email == null || email.length() > 120 || !email.matches("[^@\\s]+@[^@\\s]+\\.[^@\\s.]+")) {
            throw new ApiException(400, "Email is not valid");
        }
    }
}
