package dev.trysac.qa.components;

import dev.trysac.qa.config.QaConfig;
import java.time.Duration;
import java.util.ArrayList;
import java.util.List;
import java.util.Objects;
import java.util.function.BooleanSupplier;
import java.util.function.Supplier;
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

  /** A CSS locator for a test id narrowed by an attribute, e.g. a row of one booking. */
  public static By id(String testId, String attribute, String value) {
    return By.cssSelector("[data-testid=\"" + testId + "\"][" + attribute + "=\"" + value + "\"]");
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

  /** Waits until the located element is visible and returns it. */
  public WebElement visible(By by) {
    return waitFor(driver).until(ExpectedConditions.visibilityOfElementLocated(by));
  }

  /** Waits until no element with the test id is displayed (absent or hidden). */
  public void hidden(String testId) {
    waitFor(driver).until(ExpectedConditions.invisibilityOfElementLocated(id(testId)));
  }

  /** The elements with the test id, without waiting. */
  public List<WebElement> all(String testId) {
    return driver.findElements(id(testId));
  }

  /** The number of elements with the test id, without waiting. */
  public int count(String testId) {
    return all(testId).size();
  }

  /** Waits until exactly {@code n} elements carry the test id. */
  public void countIs(String testId, int n) {
    waitFor(driver)
        .withMessage(() -> testId + " count != " + n + " (" + count(testId) + ")")
        .until(d -> count(testId) == n);
  }

  /** One attribute of every element with the test id, in document order. */
  public List<String> attrs(String testId, String name) {
    List<String> out = new ArrayList<>();
    for (WebElement e : all(testId)) {
      String v = e.getDomAttribute(name);
      out.add(v == null ? "" : v);
    }
    return out;
  }

  /** Waits until the element's text contains {@code text}. */
  public void textContains(By by, String text) {
    waitFor(driver)
        .withMessage(() -> by + " text does not contain " + text)
        .until(d -> {
          var found = d.findElements(by);
          return !found.isEmpty() && found.get(0).getText().contains(text);
        });
  }

  /** Waits until the located element's attribute equals the value. */
  public void attributeIs(By by, String name, String value) {
    waitFor(driver)
        .withMessage(() -> by + " [" + name + "] != " + value)
        .until(d -> {
          var found = d.findElements(by);
          return !found.isEmpty() && Objects.equals(found.get(0).getDomAttribute(name), value);
        });
  }

  /**
   * Waits for a condition the page cannot express as a locator. {@code what} is the timeout
   * message, so it states the failure ("cancel is not focused"), not the condition.
   */
  public void until(String what, BooleanSupplier condition) {
    until(what, TIMEOUT, condition);
  }

  /** Waits for a condition with a custom timeout (real-time polls, deliveries). */
  public void until(String what, Duration timeout, BooleanSupplier condition) {
    new WebDriverWait(driver, timeout).withMessage(() -> what).until(d -> condition.getAsBoolean());
  }

  /** Waits until {@code value} returns non-null and returns it. */
  public <T> T await(String what, Supplier<T> value) {
    return await(what, TIMEOUT, value);
  }

  /** {@link #await(String, Supplier)} with a custom timeout. */
  public <T> T await(String what, Duration timeout, Supplier<T> value) {
    return new WebDriverWait(driver, timeout).withMessage(() -> what).until(d -> value.get());
  }

  /** Runs a script in the page and returns its result. */
  public Object js(String script, Object... args) {
    return ((JavascriptExecutor) driver).executeScript(script, args);
  }

  /**
   * Sets an input's value the way a user edit does, for controls whose typed format depends on the
   * browser locale ({@code date}, {@code datetime-local}): the native value setter plus an {@code
   * input} event, so React sees the change.
   */
  public void setValue(String testId, String value) {
    js(
        "const el = arguments[0];"
            + "const proto = Object.getPrototypeOf(el);"
            + "Object.getOwnPropertyDescriptor(proto, 'value').set.call(el, arguments[1]);"
            + "el.dispatchEvent(new Event('input', {bubbles: true}));"
            + "el.dispatchEvent(new Event('change', {bubbles: true}));",
        visible(testId),
        value);
  }

  /**
   * Waits until the shell knows the user's role: {@code /me} has loaded (the user menu carries the
   * user id) and so have the organizations (the switcher shows). Role-gated links render only after
   * both, so checking that one is absent before this passes vacuously.
   */
  public void roleKnown() {
    attributeMatches(TestId.USER_MENU, "data-user-id", Pattern.compile(".+"));
    visible(TestId.ORG_SWITCH);
  }

  /** Reloads the page. */
  public void reload() {
    driver.navigate().refresh();
  }

  private static String attr(WebDriver d, String testId, String name) {
    var found = d.findElements(id(testId));
    return found.isEmpty() ? null : found.get(0).getDomAttribute(name);
  }
}
