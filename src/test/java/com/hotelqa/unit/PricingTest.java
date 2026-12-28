package com.hotelqa.unit;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

import com.hotelqa.Pricing;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.Collections;
import java.util.List;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.ValueSource;

@Tag("unit")
class PricingTest {
    private static final BigDecimal BASE = new BigDecimal("1000.00");
    private static final LocalDate MONDAY = LocalDate.of(2027, 1, 4);

    @ParameterizedTest(name = "{0}% full costs {1}")
    @DisplayName("TC-01 Occupancy limits: 39/40 and 79/80")
    @CsvSource({"0, 900.00", "39, 900.00", "40, 1000.00", "79, 1000.00", "80, 1250.00", "100, 1250.00"})
    void occupancyBoundaries(int occupancy, BigDecimal expected) {
        assertEquals(expected, Pricing.night(BASE, MONDAY, occupancy));
    }

    @ParameterizedTest
    @DisplayName("TC-02 Occupancy outside 0 to 100 is rejected")
    @ValueSource(ints = {-1, 101})
    void impossibleOccupancy(int occupancy) {
        assertThrows(IllegalArgumentException.class, () -> Pricing.night(BASE, MONDAY, occupancy));
    }

    @ParameterizedTest(name = "January {0} costs {1}")
    @DisplayName("TC-03 Only Friday and Saturday nights cost 20% more")
    @CsvSource({"4, 1000.00", "7, 1000.00", "8, 1200.00", "9, 1200.00", "10, 1000.00"})
    void weekend(int day, BigDecimal expected) {
        assertEquals(expected, Pricing.night(BASE, LocalDate.of(2027, 1, day), 50));
    }

    @Test
    @DisplayName("TC-04 Weekend and busy increases are multiplied")
    void weekendAndBusy() {
        assertEquals(new BigDecimal("1500.00"), Pricing.night(BASE, LocalDate.of(2027, 1, 8), 80));
    }

    @ParameterizedTest(name = "{0} nights cost {1}")
    @DisplayName("TC-05 Long-stay discount starts at 7 nights")
    @CsvSource({"6, 6400.00", "7, 6660.00", "8, 7560.00"})
    void longStay(int nights, BigDecimal expected) {
        assertEquals(expected, Pricing.stay(BASE, MONDAY, Collections.nCopies(nights, 50)));
    }

    @Test
    @DisplayName("TC-06 Each night uses its own occupancy")
    void mixedOccupancy() {
        assertEquals(new BigDecimal("3150.00"), Pricing.stay(BASE, MONDAY, List.of(10, 50, 90)));
    }

    @Test
    @DisplayName("TC-07 Half a paisa rounds up")
    void rounding() {
        // 0.05 x 0.90 = 0.045
        assertEquals(new BigDecimal("0.05"), Pricing.night(new BigDecimal("0.05"), MONDAY, 0));
    }
}
