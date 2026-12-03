package dev.trysac.qa.steps;

import static org.assertj.core.api.Assertions.assertThat;

import dev.trysac.qa.api.I18n;
import dev.trysac.qa.api.Seed;
import dev.trysac.qa.bidi.NetworkTap;
import dev.trysac.qa.components.EventPage;
import dev.trysac.qa.components.LoginPage;
import dev.trysac.qa.components.TestId;
import dev.trysac.qa.components.Ui;
import dev.trysac.qa.driver.Browser;
import dev.trysac.qa.driver.E2e;
import dev.trysac.qa.support.ImageComparator;
import dev.trysac.qa.support.Scenario;
import java.awt.image.BufferedImage;
import java.io.ByteArrayInputStream;
import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.file.Path;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.regex.Pattern;
import javax.imageio.ImageIO;
import org.junit.jupiter.api.Test;
import org.openqa.selenium.By;
import org.openqa.selenium.Keys;
import org.openqa.selenium.OutputType;
import org.openqa.selenium.TakesScreenshot;
import org.openqa.selenium.WebDriver;
import org.openqa.selenium.WebElement;
import org.openqa.selenium.chromium.HasCdp;
import org.openqa.selenium.interactions.Actions;
import org.openqa.selenium.support.ui.Select;
import tools.jackson.databind.JsonNode;

/** Port of L42 {@code pw/tests/r7.spec.ts}: the lab extras R7-001…012, one per seeded defect. */
@E2e
class LabExtrasE2eTest {

  private static final Seed.Event OPEN = Seed.event("northwindOpen");
  private static final String NORTHWIND = Seed.org("northwind").id();
  private static final Path BASELINES = Path.of("src", "test", "resources", "visual");

  @Test
  @Scenario("R7-001")
  void keyboardOnlyBookingAndADraftEventCannotBeBooked(Browser browser) {
    var ui = browser.ui();
    var keys = new Actions(browser.driver());
    var event = new EventPage(ui);
    new LoginPage(ui).login("ava");
    event.open(OPEN.id());
    ui.js("arguments[0].focus();", ui.visible(TestId.SEATS_INPUT));
    keys.sendKeys(Keys.TAB).perform();
    ShellE2eTest.focused(ui, TestId.BOOK_BUTTON);
    keys.sendKeys(Keys.ENTER).perform();
    ui.visible(TestId.BOOKING_DIALOG);
    keys.sendKeys(Keys.TAB).perform();
    ShellE2eTest.focused(ui, TestId.BOOKING_CONFIRM);
    keys.sendKeys(Keys.ENTER).perform();
    ui.attributeIs(TestId.BOOKING_RESULT, "data-booking-status", "confirmed");

    event.open(Seed.event("northwindDraft").id());
    assertThat(ui.visible(TestId.BOOK_BUTTON).isEnabled()).isFalse();
    ui.visible(TestId.NOT_BOOKABLE);
  }

  /**
   * The confirm button is disabled while sending, so Chrome drops its focus. A keyboard user who
   * moves to Cancel during a slow request must keep that focus when the problem arrives (B18).
   */
  @Test
  @Scenario("R7-002")
  void focusStaysInTheBookingDialogOnThe409EventFullProblem(Browser browser) {
    var ui = browser.ui();
    var net = browser.network();
    browser.console().allow("status of 409");
    new LoginPage(ui).login("emma");
    var event = new EventPage(ui).open(OPEN.id());
    NetworkTap.Gate gate = net.gate();
    net.on(NetworkTap.bookingPost(), 1, held -> gate.then(() -> held.problem(409, "event-full")));
    event.openBookingDialog();
    WebElement dialog = ui.visible(TestId.BOOKING_DIALOG);
    ui.click(TestId.BOOKING_CONFIRM);
    ui.until("confirm is not disabled", () -> !ui.visible(TestId.BOOKING_CONFIRM).isEnabled());
    WebElement cancel = Steps.buttonNamed(ui, dialog, I18n.t("en", "app.cancel"));
    ui.js("arguments[0].focus();", cancel);
    ui.until("cancel is not focused", () -> isFocused(browser.driver(), cancel));
    gate.release();
    ui.until(
        "no problem alert in the dialog",
        () ->
            dialog.findElements(Ui.id(TestId.PROBLEM_ALERT)).stream()
                .anyMatch(WebElement::isDisplayed));
    assertThat(isFocused(browser.driver(), cancel))
        .as("focus must stay inside the dialog after the problem")
        .isTrue();
  }

  /** L42 runs a fake clock; this waits for the next real 10 s polls (ADR-0008). */
  @Test
  @Scenario("R7-003")
  void aFailedPollShowsTheProblemAndTheNextPollAfterRecoveryRefreshesSeats(Browser browser) {
    var ui = browser.ui();
    var net = browser.network();
    browser.console().allow("status of 503");
    new LoginPage(ui).login("emma");
    new EventPage(ui).open(OPEN.id());
    ui.attributeIs(
        TestId.AVAILABILITY,
        "data-seats-available",
        String.valueOf(OPEN.capacity() - OPEN.seatsTaken()));
    net.on(NetworkTap.availability(), 1, held -> held.problem(503, "unavailable"));
    ui.until(
        "no problem alert after a failed poll",
        Steps.ONE_POLL,
        () -> !browser.driver().findElements(Ui.id(TestId.PROBLEM_ALERT)).isEmpty());
    browser.api().book("sofia", NORTHWIND, OPEN.id(), 2);
    String expected = String.valueOf(OPEN.capacity() - OPEN.seatsTaken() - 2);
    ui.until(
        "seats did not refresh to " + expected,
        Steps.ONE_POLL,
        () ->
            expected.equals(
                ui.visible(TestId.AVAILABILITY).getDomAttribute("data-seats-available")));
  }

  @Test
  @Scenario("R7-004")
  void editingAStaleEventShowsThe412ConflictView(Browser browser) {
    var ui = browser.ui();
    var api = browser.api();
    browser.console().allow("status of 412");
    new LoginPage(ui).login("ava");
    ui.open("/manage/events");
    WebElement row = ui.visible(Ui.id(TestId.EVENT_ROW, "data-event-id", OPEN.id()));
    Steps.buttonNamed(ui, row, I18n.t("en", "app.edit")).click();
    ui.visible(TestId.EVENT_FORM);
    String path = "/orgs/" + NORTHWIND + "/events/" + OPEN.id();
    String etag = api.call("ava", "GET", path).expect(200, "get event").headers().get("etag");
    assertThat(etag).isNotBlank();
    api.call(
            "ava",
            "PATCH",
            path,
            Map.of("title", OPEN.title() + " (server)"),
            Map.of("If-Match", etag))
        .expect(200, "patch event");
    ui.fill(TestId.EVENT_FIELD_TITLE, OPEN.title() + " (mine)");
    ui.click(TestId.EVENT_FORM_SUBMIT);
    String conflict = I18n.t("en", "manage.conflict");
    ui.until(
        "no alert with " + conflict,
        () ->
            browser.driver().findElements(By.cssSelector("[role=alert]")).stream()
                .anyMatch(a -> a.isDisplayed() && a.getText().contains(conflict)));
  }

  @Test
  @Scenario("R7-005")
  void aDoubleClickOnASlowNetworkSendsOneBookingWithOneKey(Browser browser) {
    var ui = browser.ui();
    var net = browser.network();
    new LoginPage(ui).login("emma");
    var event = new EventPage(ui).open(OPEN.id());
    NetworkTap.Gate gate = net.gate();
    net.on(NetworkTap.bookingPost(), held -> gate.then(held::proceed));
    event.openBookingDialog();
    new Actions(browser.driver()).doubleClick(ui.visible(TestId.BOOKING_CONFIRM)).perform();
    ui.until("no booking POST", () -> !net.requests(NetworkTap.bookingPost()).isEmpty());
    gate.release();
    ui.attributeIs(TestId.BOOKING_RESULT, "data-booking-status", "confirmed");
    assertThat(keys(net)).as("one POST, one Idempotency-Key").hasSize(1);
  }

  @Test
  @Scenario("R7-006")
  void switchingToEsTranslatesTheBookButtonAndSendsAcceptLanguageEs(Browser browser) {
    var ui = browser.ui();
    var net = browser.network();
    new LoginPage(ui).login("emma");
    new EventPage(ui).open(OPEN.id());
    new Select(ui.visible(TestId.LANG_SWITCH)).selectByValue("es");
    ShellE2eTest.htmlIs(ui, "lang", "es");
    int before = orgRequests(net).size();
    ui.reload();
    NetworkTap.Request request =
        ui.await(
            "no API request after the reload",
            () -> {
              List<NetworkTap.Request> all = orgRequests(net);
              return all.size() > before ? all.get(before) : null;
            });
    assertThat(request.header("accept-language").orElse("")).matches("^es.*");
    String book = I18n.t("es", "event.book");
    ui.textContains(Ui.id(TestId.BOOK_BUTTON), book);
    WebElement button = ui.visible(TestId.BOOK_BUTTON);
    assertThat(button.getAccessibleName()).isEqualTo(book);
    assertThat(button.getText()).isEqualTo(book);
  }

  @Test
  @Scenario("R7-007")
  void eventTimesFollowTheVenueTimeZoneMadridVsLima(Browser browser) {
    var ui = browser.ui();
    var api = browser.api();
    JsonNode madrid = api.publishedEvent("carmen", "ct-madrid", "Madrid evening talk", 1440, 10);
    JsonNode lima = api.publishedEvent("carmen", "ct-lima", "Lima evening talk", 1440, 10);
    new LoginPage(ui).login("emma", "casa-del-taller");
    var page = new EventPage(ui);
    for (var pair :
        List.of(
            Map.entry(madrid, Seed.venue("ct-madrid").timezone()),
            Map.entry(lima, Seed.venue("ct-lima").timezone()))) {
      page.open(pair.getKey().path("id").asString());
      String expected =
          (String)
              ui.js(
                  "return new Intl.DateTimeFormat('en-CA', {dateStyle: 'medium',"
                      + " timeStyle: 'short', timeZone: arguments[1]}).format(new Date(arguments[0]));",
                  pair.getKey().path("start").asString(),
                  pair.getValue());
      ui.until(
          "event-when != " + expected + " in " + pair.getValue(),
          () -> expected.equals(ui.visible(TestId.EVENT_WHEN).getText()));
    }
  }

  @Test
  @Scenario("R7-008")
  void theCsvExportEscapesAFormulaInANewAttendeeName(Browser browser) {
    var ui = browser.ui();
    var api = browser.api();
    var eve = Seed.user("eve");
    JsonNode seedRow =
        bookings(browser, OPEN, "&status=confirmed").stream()
            .filter(b -> eve.id().equals(b.path("userId").asString()))
            .findFirst()
            .orElseThrow(() -> new AssertionError("eve holds no confirmed seed booking"));
    api.call(
            "eve",
            "POST",
            "/orgs/" + NORTHWIND + "/bookings/" + seedRow.path("id").asString() + "/cancel")
        .expect(200, "cancel eve's seed booking");
    String fresh = api.book("eve", NORTHWIND, OPEN.id(), 1).path("id").asString();

    new LoginPage(ui).login("noah");
    ui.open("/staff");
    new Select(ui.visible(TestId.STAFF_EVENT_SELECT)).selectByValue(OPEN.id());
    ui.click(TestId.CSV_DOWNLOAD);
    Steps.Download csv = Steps.download(ui, browser.downloads(), ".csv");
    String row =
        csv.lines().stream()
            .filter(l -> l.startsWith(fresh))
            .findFirst()
            .orElseThrow(() -> new AssertionError("the new booking is not exported"));
    assertThat(row).contains(("'" + eve.displayName()).replace("\"", "\"\""));
    assertThat(Pattern.compile("(?m)(^|,)\"?=HYPERLINK").matcher(csv.text()).find()).isFalse();
  }

  /**
   * L42 fixes the page clock; Selenium cannot, so the screens are chosen to show no relative time
   * (ADR-0008). Viewports are set through CDP device metrics; baselines live in {@code
   * src/test/resources/visual} ({@code UPDATE_SNAPSHOTS=1} rewrites them).
   */
  @Test
  @Scenario("R7-009")
  void visualRegressionOnFourScreensAtThreeSizes(Browser browser) {
    var ui = browser.ui();
    var images = new ImageComparator(BASELINES, ImageComparator.updateRequested(System.getenv()));
    ui.open("/login");
    ui.visible(TestId.LOGIN_SUBMIT);
    shoot(browser, images, "login");
    new LoginPage(ui).login("emma");
    Steps.idle(ui);
    shoot(browser, images, "agenda");
    new EventPage(ui).open(OPEN.id());
    shoot(browser, images, "event");
    ui.open("/my-bookings");
    ui.until(
        "my bookings did not load",
        () ->
            !browser.driver().findElements(Ui.id(TestId.MY_BOOKINGS_TABLE)).isEmpty()
                || !browser.driver().findElements(Ui.id(TestId.MY_BOOKINGS_EMPTY)).isEmpty());
    shoot(browser, images, "my-bookings");
  }

  @Test
  @Scenario("R7-010")
  void theDarkModeEventPageHasAnAccessibleBookButton(Browser browser) {
    var ui = browser.ui();
    Steps.colorScheme(browser.driver(), "dark");
    new LoginPage(ui).login("emma");
    new EventPage(ui).open(OPEN.id());
    ShellE2eTest.htmlIs(ui, "data-theme", "dark");
    assertThat(ui.visible(TestId.BOOK_BUTTON).getAccessibleName())
        .isEqualTo(I18n.t("en", "event.book"));
    assertThat(Steps.seriousViolations(browser.driver(), Steps.WCAG)).isEmpty();
  }

  @Test
  @Scenario("R7-011")
  void aSessionThatExpiresMidBookingSignsInAgainWithoutADoubleBooking(Browser browser) {
    var ui = browser.ui();
    var net = browser.network();
    browser.console().allow("status of 401");
    new LoginPage(ui).login("emma");
    var event = new EventPage(ui).open(OPEN.id());
    net.on(NetworkTap.bookingPost(), 1, held -> held.problem(401, "unauthorized"));
    event.openBookingDialog();
    ui.click(TestId.BOOKING_CONFIRM);
    ui.attributeIs(TestId.BOOKING_RESULT, "data-booking-status", "confirmed");
    List<String> keys = keys(net);
    assertThat(keys).as("the forged 401 and the replay").hasSize(2);
    assertThat(new HashSet<>(keys)).as("the replay reuses the Idempotency-Key").hasSize(1);
    ui.reload();
    ui.attributeIs(TestId.AVAILABILITY, "data-seats-taken", String.valueOf(OPEN.seatsTaken() + 1));
  }

  @Test
  @Scenario("R7-012")
  void theWaitlistPositionIsCorrectAfterAPromotion(Browser browser) {
    var ui = browser.ui();
    var event = Seed.event("northwindWaitlist");
    String eve = Seed.user("eve").id();
    JsonNode eves =
        bookings(browser, event, "").stream()
            .filter(b ->
                eve.equals(b.path("userId").asString())
                    && "confirmed".equals(b.path("status").asString()))
            .findFirst()
            .orElseThrow(() -> new AssertionError("the seed has no confirmed booking of eve"));
    browser
        .api()
        .call(
            "ava",
            "POST",
            "/orgs/" + NORTHWIND + "/bookings/" + eves.path("id").asString() + "/cancel")
        .expect(200, "cancel eve's booking");
    long waiting =
        bookings(browser, event, "").stream()
            .filter(b -> "waitlisted".equals(b.path("status").asString()))
            .count();

    new LoginPage(ui).login("sofia");
    new EventPage(ui).open(event.id());
    ui.click(TestId.WAITLIST_BUTTON);
    ui.visible(TestId.BOOKING_DIALOG);
    ui.click(TestId.BOOKING_CONFIRM);
    ui.attributeIs(TestId.BOOKING_RESULT, "data-booking-status", "waitlisted");
    ui.textContains(
        Ui.id(TestId.BOOKING_RESULT),
        I18n.t("en", "booking.waitlisted", Map.of("position", waiting + 1)));
  }

  private static boolean isFocused(WebDriver driver, WebElement element) {
    return element.equals(driver.switchTo().activeElement());
  }

  private static List<String> keys(NetworkTap net) {
    return net.requests(NetworkTap.bookingPost()).stream()
        .map(r -> r.header("idempotency-key").orElse(""))
        .toList();
  }

  private static List<NetworkTap.Request> orgRequests(NetworkTap net) {
    return net.requests(r -> r.path().startsWith("/api/v1/orgs/"));
  }

  private static List<JsonNode> bookings(Browser browser, Seed.Event event, String query) {
    JsonNode data =
        browser
            .api()
            .call(
                "ava",
                "GET",
                "/orgs/" + event.orgId() + "/events/" + event.id() + "/bookings?limit=100" + query)
            .expect(200, "list bookings")
            .json()
            .path("data");
    return data.valueStream().toList();
  }

  private record Size(String name, int width, int height) {}

  private static final List<Size> SIZES =
      List.of(
          new Size("desktop", 1280, 800),
          new Size("tablet", 768, 1024),
          new Size("mobile", 375, 812));

  private static void shoot(Browser browser, ImageComparator images, String screen) {
    HasCdp cdp = (HasCdp) browser.driver();
    try {
      for (Size s : SIZES) {
        cdp.executeCdpCommand(
            "Emulation.setDeviceMetricsOverride",
            Map.of(
                "width", s.width(), "height", s.height(), "deviceScaleFactor", 1, "mobile", false));
        browser.ui().js("document.activeElement && document.activeElement.blur();");
        browser.ui().until("layout did not settle", () -> settled(browser.ui(), s.width()));
        byte[] png = ((TakesScreenshot) browser.driver()).getScreenshotAs(OutputType.BYTES);
        images.assertMatches(screen + "-" + s.name(), read(png));
      }
    } finally {
      cdp.executeCdpCommand("Emulation.clearDeviceMetricsOverride", Map.of());
    }
  }

  private static boolean settled(Ui ui, int width) {
    Object w = ui.js("return window.innerWidth;");
    return w instanceof Number n && n.intValue() == width;
  }

  private static BufferedImage read(byte[] png) {
    try {
      return ImageIO.read(new ByteArrayInputStream(png));
    } catch (IOException e) {
      throw new UncheckedIOException(e);
    }
  }
}
