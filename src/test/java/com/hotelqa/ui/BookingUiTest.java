package com.hotelqa.ui;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.hotelqa.support.AppTest;
import com.hotelqa.ui.pages.BookingPage;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.openqa.selenium.WebDriver;
import org.openqa.selenium.chrome.ChromeDriver;
import org.openqa.selenium.chrome.ChromeOptions;

@Tag("ui")
class BookingUiTest extends AppTest {
    private WebDriver driver;
    private BookingPage page;

    @BeforeEach
    void openBrowser() {
        ChromeOptions options = new ChromeOptions();
        options.addArguments("--headless=new", "--window-size=1200,900", "--no-sandbox");
        driver = new ChromeDriver(options);
        page = new BookingPage(driver, baseUrl);
    }

    @AfterEach
    void closeBrowser() {
        driver.quit();
    }

    @Test
    @DisplayName("TC-25 Search, book and cancel from start to finish")
    void bookAndCancel() {
        page.search("2027-01-11", "2027-01-13", 2);
        assertEquals(10, page.roomCount());
        assertEquals("₹3600.00", page.priceOf("Standard 101"));

        page.chooseRoom("Standard 101").confirm("Asha Rao", "asha@example.com");
        assertEquals("CONFIRMED", page.status());
        assertEquals("Asha Rao, Standard 101, 2027-01-11 to 2027-01-13, ₹3600.00", page.summary());

        page.cancel();
        assertEquals("CANCELLED", page.status());
        assertFalse(page.canCancel());
    }

    @Test
    @DisplayName("TC-26 Wrong dates show the error message")
    void wrongDates() {
        page.search("2027-01-13", "2027-01-11", 2);
        assertEquals("Check-out must be after check-in", page.error());
    }

    @Test
    @DisplayName("TC-27 A bad email keeps the form open so it can be corrected")
    void badEmailThenFix() {
        page.search("2027-01-11", "2027-01-13", 2).chooseRoom("Deluxe 201").confirm("Asha Rao", "asha@");
        assertEquals("Email is not valid", page.error());
        page.confirm("Asha Rao", "asha@example.com");
        assertEquals("CONFIRMED", page.status());
    }

    @Test
    @DisplayName("TC-28 A room taken by someone else in the meantime shows an error")
    void roomJustTaken() throws Exception {
        page.search("2027-01-11", "2027-01-13", 2).chooseRoom("Standard 101");
        post("/api/bookings", booking(1, "2027-01-11", "2027-01-13"));
        page.confirm("Asha Rao", "asha@example.com");
        assertEquals("Room is already booked for these dates", page.error());
    }

    @Test
    @DisplayName("TC-29 No rooms message for a group that is too large")
    void noRooms() {
        assertTrue(page.search("2027-01-11", "2027-01-13", 5).showsNoRooms());
    }

    @Test
    @DisplayName("TC-30 HTML in a name is shown as text and does not run")
    void htmlInName() {
        page.search("2027-01-11", "2027-01-13", 2).chooseRoom("Standard 101")
                .confirm("<img src=x onerror=alert(1)>", "asha@example.com");
        assertEquals("CONFIRMED", page.status());
        assertTrue(page.summary().startsWith("<img src=x onerror=alert(1)>"));
    }

    @Test
    @DisplayName("TC-32 Double clicking Confirm makes one booking and shows no error (BUG-02)")
    void doubleClick() throws Exception {
        page.search("2027-01-11", "2027-01-13", 2).chooseRoom("Standard 101")
                .doubleClickConfirm("Asha Rao", "asha@example.com");
        assertEquals("CONFIRMED", page.status());
        Thread.sleep(500); // give a wrong second request time to come back
        assertEquals("", page.errorNow());
    }

    @Test
    @DisplayName("TC-34 The form is empty for the next guest (BUG-04)")
    void formIsCleared() {
        page.search("2027-01-11", "2027-01-13", 2).chooseRoom("Standard 101").confirm("Asha Rao", "asha@example.com");
        assertEquals("CONFIRMED", page.status());
        page.search("2027-01-11", "2027-01-13", 2).chooseRoom("Standard 102");
        assertEquals("", page.fieldValue("name"));
        assertEquals("", page.fieldValue("email"));
    }
}
