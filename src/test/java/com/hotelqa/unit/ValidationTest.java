package com.hotelqa.unit;

import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

import com.hotelqa.ApiException;
import com.hotelqa.Validation;
import java.time.LocalDate;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.ValueSource;

@Tag("unit")
class ValidationTest {
    private static final LocalDate TODAY = LocalDate.of(2027, 1, 4);

    @ParameterizedTest(name = "today+{0} to today+{1}, {2} guests")
    @DisplayName("TC-08 Valid stays: today, 1 night, 30 nights, 1 guest")
    @CsvSource({"0, 1, 2", "5, 35, 2", "0, 1, 1"})
    void validStays(int in, int out, int guests) {
        assertDoesNotThrow(() -> Validation.stay(TODAY.plusDays(in), TODAY.plusDays(out), guests, TODAY));
    }

    @ParameterizedTest(name = "{3}")
    @DisplayName("TC-09 Invalid stays are rejected with the right message")
    @CsvSource({
        "-1, 1, 2, Check-in date is in the past",
        "3, 3, 2, Check-out must be after check-in",
        "3, 2, 2, Check-out must be after check-in",
        "0, 31, 2, A stay can be at most 30 nights",
        "0, 1, 0, At least 1 guest is required"
    })
    void invalidStays(int in, int out, int guests, String message) {
        ApiException e = assertThrows(ApiException.class,
                () -> Validation.stay(TODAY.plusDays(in), TODAY.plusDays(out), guests, TODAY));
        assertEquals(400, e.status);
        assertEquals(message, e.getMessage());
    }

    @ParameterizedTest
    @DisplayName("TC-10 Badly formed emails are rejected")
    @ValueSource(strings = {"", "asha", "asha@", "@mail.com", "asha@mail", "a b@mail.com", "a@@mail.com"})
    void badEmails(String email) {
        assertThrows(ApiException.class, () -> Validation.guest("Asha", email));
    }

    @Test
    @DisplayName("TC-11 Name length limits: 1 and 100 pass, blank and 101 fail")
    void nameLength() {
        assertDoesNotThrow(() -> Validation.guest("A", "a@mail.com"));
        assertDoesNotThrow(() -> Validation.guest("A".repeat(100), "a@mail.com"));
        assertThrows(ApiException.class, () -> Validation.guest("   ", "a@mail.com"));
        assertThrows(ApiException.class, () -> Validation.guest("A".repeat(101), "a@mail.com"));
    }
}
