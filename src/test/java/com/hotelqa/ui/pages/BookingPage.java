package com.hotelqa.ui.pages;

import java.time.Duration;
import java.util.List;
import org.openqa.selenium.By;
import org.openqa.selenium.JavascriptExecutor;
import org.openqa.selenium.NoSuchElementException;
import org.openqa.selenium.WebDriver;
import org.openqa.selenium.WebElement;
import org.openqa.selenium.interactions.Actions;
import org.openqa.selenium.support.ui.ExpectedConditions;
import org.openqa.selenium.support.ui.FluentWait;

/** Page object: the tests call these methods and never touch locators. */
public class BookingPage {
    private static final By RESULTS = By.id("results");
    private static final By ROWS = By.cssSelector("#rooms tr");
    private static final By DONE = By.id("done");
    private static final By ERROR = By.id("error");
    private final WebDriver driver;
    private final FluentWait<WebDriver> wait;

    public BookingPage(WebDriver driver, String url) {
        this.driver = driver;
        // Angular adds parts of the page when they are needed, so "not there yet" must not fail the wait
        this.wait = new FluentWait<>(driver).withTimeout(Duration.ofSeconds(10))
                .pollingEvery(Duration.ofMillis(100)).ignoring(NoSuchElementException.class);
        driver.get(url);
    }

    public BookingPage search(String checkIn, String checkOut, int guests) {
        setDate("checkIn", checkIn);
        setDate("checkOut", checkOut);
        type("guests", String.valueOf(guests));
        driver.findElement(By.id("searchBtn")).click();
        return this;
    }

    public int roomCount() {
        wait.until(ExpectedConditions.visibilityOfElementLocated(RESULTS));
        return driver.findElements(ROWS).size();
    }

    public boolean showsNoRooms() {
        wait.until(ExpectedConditions.visibilityOfElementLocated(RESULTS));
        return exists("none");
    }

    public String priceOf(String room) {
        return row(room).findElements(By.tagName("td")).get(2).getText();
    }

    public BookingPage chooseRoom(String room) {
        row(room).findElement(By.tagName("button")).click();
        return this;
    }

    public BookingPage confirm(String name, String email) {
        type("name", name);
        type("email", email);
        driver.findElement(By.id("bookBtn")).click();
        return this;
    }

    public BookingPage doubleClickConfirm(String name, String email) {
        type("name", name);
        type("email", email);
        new Actions(driver).doubleClick(driver.findElement(By.id("bookBtn"))).perform();
        return this;
    }

    public BookingPage cancel() {
        driver.findElement(By.id("cancelBtn")).click();
        wait.until(ExpectedConditions.textToBe(By.id("status"), "CANCELLED"));
        return this;
    }

    public String status() {
        wait.until(ExpectedConditions.visibilityOfElementLocated(DONE));
        return driver.findElement(By.id("status")).getText();
    }

    public String summary() {
        return driver.findElement(By.id("summary")).getText();
    }

    public boolean canCancel() {
        return exists("cancelBtn");
    }

    public String error() {
        return wait.until(d -> {
            String text = d.findElement(ERROR).getText();
            return text.isEmpty() ? null : text;
        });
    }

    public String errorNow() {
        return driver.findElement(ERROR).getText();
    }

    public String fieldValue(String id) {
        return wait.until(ExpectedConditions.visibilityOfElementLocated(By.id(id))).getAttribute("value");
    }

    private WebElement row(String room) {
        wait.until(ExpectedConditions.visibilityOfElementLocated(RESULTS));
        List<WebElement> rows = driver.findElements(ROWS);
        return rows.stream().filter(r -> r.getText().startsWith(room)).findFirst()
                .orElseThrow(() -> new AssertionError(room + " is not in the results"));
    }

    private void type(String id, String text) {
        WebElement field = wait.until(ExpectedConditions.visibilityOfElementLocated(By.id(id)));
        field.clear();
        field.sendKeys(text);
    }

    // Angular removes hidden parts from the page, so look for the element instead of its visibility
    private boolean exists(String id) {
        return !driver.findElements(By.id(id)).isEmpty();
    }

    // Typing into a date box depends on the browser's language, so set the value directly.
    // The input event tells Angular that the value has changed.
    private void setDate(String id, String value) {
        ((JavascriptExecutor) driver).executeScript(
                "const box = document.getElementById(arguments[0]); box.value = arguments[1];"
                + "box.dispatchEvent(new Event('input'));", id, value);
    }
}
