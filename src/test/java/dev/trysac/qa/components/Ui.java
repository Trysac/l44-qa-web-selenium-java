package dev.trysac.qa.components;

import dev.trysac.qa.config.QaConfig;
import java.time.Duration;
import java.util.Objects;
import java.util.regex.Pattern;
import org.openqa.selenium.By;
import org.openqa.selenium.JavascriptExecutor;
import org.openqa.selenium.WebDriver;
import org.openqa.selenium.WebElement;
import org.openqa.selenium.support.ui.ExpectedConditions;
import org.openqa.selenium.support.ui.WebDriverWait;

/** Locators by {@code data-testid} and explicit waits (ADR-0002: no sleeps, no implicit wait). */
public final class Ui {

  /** The default wait, matching the Playwright expect timeout of L42. */
  public static final Duration TIMEOUT = Duration.ofSeconds(10);

  private final WebDriver driver;
  private final QaConfig config;

  public Ui(WebDriver driver, QaConfig config) {
    this.driver = driver;
    this.config = config;
  }

  /** A CSS locator for one contract test id. */
  public static By id(String testId) {
    return By.cssSelector("[data-testid=\"" + testId + "\"]");
  }

  /** A wait on any driver with the default timeout. */
  public static WebDriverWait waitFor(WebDriver driver) {
    return new WebDriverWait(driver, TIMEOUT);
  }

  public WebDriver driver() {
    return driver;
  }

  /** Navigates to a web route such as {@code /login}. */
  public void open(String path) {
    driver.get(config.web(path).toString());
  }

  /** Waits until the element is visible and returns it. */
  public WebElement visible(String testId) {
    return waitFor(driver).until(ExpectedConditions.visibilityOfElementLocated(id(testId)));
  }

  /** Waits until the element is clickable and clicks it. */
  public void click(String testId) {
    waitFor(driver).until(ExpectedConditions.elementToBeClickable(id(testId))).click();
  }

  /** Clears the field and types into it. */
  public void fill(String testId, String text) {
    WebElement field = visible(testId);
    field.clear();
    field.sendKeys(text);
  }

  /** Waits until the attribute equals the value. */
  public void attributeIs(String testId, String name, String value) {
    waitFor(driver)
        .withMessage(() -> testId + " [" + name + "] != " + value)
        .until(d -> Objects.equals(attr(d, testId, name), value));
  }

  /** Waits until the attribute matches the pattern (find). */
  public void attributeMatches(String testId, String name, Pattern pattern) {
    waitFor(driver)
        .withMessage(() -> testId + " [" + name + "] !~ " + pattern)
        .until(d -> {
          String v = attr(d, testId, name);
          return v != null && pattern.matcher(v).find();
        });
  }

  /** Waits until {@code location.pathname + search} matches the pattern (find). */
  public void urlMatches(Pattern pattern) {
    waitFor(driver)
        .withMessage(() -> "URL !~ " + pattern + " (" + pathname() + ")")
        .until(d -> pattern.matcher(pathname()).find());
  }

  /** The current {@code location.pathname + location.search}. */
  public String pathname() {
    return (String)
        ((JavascriptExecutor) driver).executeScript("return location.pathname + location.search;");
  }

  /** The test id of the focused element, or {@code null}. */
  public String focusedTestId() {
    return (String)
        ((JavascriptExecutor) driver)
            .executeScript("return document.activeElement?.getAttribute('data-testid') ?? null;");
  }

  private static String attr(WebDriver d, String testId, String name) {
    var found = d.findElements(id(testId));
    return found.isEmpty() ? null : found.get(0).getDomAttribute(name);
  }
}
