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
import dev.trysac.qa.support.Scenario;
import java.util.List;
import java.util.regex.Pattern;
import org.junit.jupiter.api.Test;
import tools.jackson.databind.JsonNode;

/** Port of the vendor {@code event.spec.ts}: detail, polling, booking, retry, waitlist. */
@E2e
class EventE2eTest {

  private static final Seed.Event OPEN = Seed.event("northwindOpen");

  @Test
  @Scenario("E2E-008")
  void theEventDetailShowsTheSeedAvailability(Browser browser) {
    var ui = browser.ui();
    new LoginPage(ui).login("emma");
    ui.fill(TestId.FILTER_TEXT, OPEN.title());
    ui.click(TestId.FILTER_APPLY);
    ui.visible(Ui.id(TestId.EVENT_CARD, "data-event-id", OPEN.id()))
        .findElement(Ui.id(TestId.EVENT_CARD_LINK))
        .click();
    ui.urlMatches(Pattern.compile("/events/" + OPEN.id() + "$"));
    ui.textContains(Ui.id(TestId.EVENT_TITLE), OPEN.title());
    assertThat(ui.visible(TestId.EVENT_TITLE).getText()).isEqualTo(OPEN.title());
    ui.attributeIs(TestId.EVENT_WHEN, "datetime", OPEN.startText());
    var availability = ui.visible(TestId.AVAILABILITY);
    assertThat(availability.getAriaRole()).isEqualTo("region");
    ui.attributeIs(TestId.AVAILABILITY, "aria-live", "polite");
    ui.attributeIs(TestId.AVAILABILITY, "data-capacity", String.valueOf(OPEN.capacity()));
    ui.attributeIs(TestId.AVAILABILITY, "data-seats-taken", String.valueOf(OPEN.seatsTaken()));
    ui.attributeIs(
        TestId.AVAILABILITY,
        "data-seats-available",
        String.valueOf(OPEN.capacity() - OPEN.seatsTaken()));
    assertThat(ui.visible(TestId.BOOK_BUTTON).isEnabled()).isTrue();
  }

  /**
   * L42 advances a fake clock 10 s; Selenium has no clock control, so this waits for the next real
   * poll (ADR-0008).
   */
  @Test
  @Scenario("E2E-009")
  void availabilityIsPolledEvery10sWithIfNoneMatch(Browser browser) {
    var ui = browser.ui();
    new LoginPage(ui).login("emma");
    var net = browser.network();
    ui.open("/events/" + OPEN.id());
    NetworkTap.Response first =
        ui.await(
            "no 200 availability response",
            () ->
                net.responses(NetworkTap.availability()).stream()
                    .filter(r -> r.status() == 200)
                    .findFirst()
                    .orElse(null));
    String etag = first.header("etag").orElse("");
    assertThat(etag).as("availability must carry a strong ETag").matches("^\"[^\"]+\"$");

    NetworkTap.Response second =
        ui.await(
            "no conditional availability poll",
            Steps.ONE_POLL,
            () -> {
              var conditional =
                  net.responses(NetworkTap.availability()).stream()
                      .filter(r -> r.request().header("if-none-match").isPresent())
                      .toList();
              return conditional.isEmpty() ? null : conditional.get(0);
            });
    assertThat(second.request().header("if-none-match")).contains(etag);
    assertThat(second.status()).isEqualTo(304);
    ui.attributeIs(
        TestId.AVAILABILITY,
        "data-seats-available",
        String.valueOf(OPEN.capacity() - OPEN.seatsTaken()));
  }

  /**
   * BiDi {@code beforeRequestSent} carries no request body, so {@code {seats: 2}} is checked on the
   * stored booking through the API instead of on the wire (ADR-0004).
   */
  @Test
  @Scenario("E2E-010")
  void bookingSendsAClientGeneratedIdempotencyKeyAndConfirms(Browser browser) {
    var ui = browser.ui();
    var net = browser.network();
    new LoginPage(ui).login("emma");
    new EventPage(ui).open(OPEN.id());
    ui.fill(TestId.SEATS_INPUT, "2");
    ui.click(TestId.BOOK_BUTTON);
    var dialog = ui.visible(TestId.BOOKING_DIALOG);
    assertThat(dialog.getAriaRole()).isEqualTo("dialog");
    assertThat(dialog.getAccessibleName()).isEqualTo(I18n.t("en", "booking.confirmTitle"));
    ui.click(TestId.BOOKING_CONFIRM);
    NetworkTap.Response post =
        ui.await(
            "no booking POST response",
            () -> net.responses(NetworkTap.bookingPost()).stream().findFirst().orElse(null));
    assertThat(post.request().header("idempotency-key"))
        .hasValueSatisfying(k -> assertThat(k).matches(Steps.UUID));
    assertThat(post.status()).isEqualTo(201);
    ui.attributeIs(TestId.BOOKING_RESULT, "data-booking-status", "confirmed");
    ui.attributeMatches(TestId.BOOKING_RESULT, "data-booking-id", Steps.UUID);
    ui.attributeIs(
        TestId.AVAILABILITY,
        "data-seats-available",
        String.valueOf(OPEN.capacity() - OPEN.seatsTaken() - 2));
    String bookingId = ui.visible(TestId.BOOKING_RESULT).getDomAttribute("data-booking-id");
    assertThat(booking(browser, OPEN, bookingId).path("seats").asInt()).isEqualTo(2);
  }

  @Test
  @Scenario("E2E-011")
  void aRetryAfterANetworkFailureReusesTheSameIdempotencyKey(Browser browser) {
    var ui = browser.ui();
    var net = browser.network();
    new LoginPage(ui).login("emma");
    new EventPage(ui).open(OPEN.id());
    net.on(NetworkTap.bookingPost(), 1, NetworkTap.Held::fail);
    browser.console().allow("net::ERR_FAILED", "Failed to fetch");
    ui.click(TestId.BOOK_BUTTON);
    ui.click(TestId.BOOKING_CONFIRM);
    ui.click(TestId.BOOKING_RETRY);
    ui.attributeIs(TestId.BOOKING_RESULT, "data-booking-status", "confirmed");
    List<String> keys =
        net.requests(NetworkTap.bookingPost()).stream()
            .map(r -> r.header("idempotency-key").orElse(""))
            .toList();
    assertThat(keys).hasSize(2);
    assertThat(keys.get(0)).matches(Steps.UUID);
    assertThat(keys.get(1)).isEqualTo(keys.get(0));
  }

  @Test
  @Scenario("E2E-012")
  void aFullEventWithoutWaitlistCannotBeBooked(Browser browser) {
    var ui = browser.ui();
    var full = Seed.event("northwindFull");
    new LoginPage(ui).login("emma");
    ui.open("/events/" + full.id());
    ui.attributeIs(TestId.AVAILABILITY, "data-seats-available", "0");
    assertThat(ui.visible(TestId.BOOK_BUTTON).isEnabled()).isFalse();
    ui.countIs(TestId.WAITLIST_BUTTON, 0);
    ui.visible(TestId.NOT_BOOKABLE);
  }

  @Test
  @Scenario("E2E-013")
  void joiningTheWaitlistOfAFullEventReturnsAWaitlistedBooking(Browser browser) {
    var ui = browser.ui();
    var wl = Seed.event("northwindWaitlist");
    new LoginPage(ui).login("sofia");
    ui.open("/events/" + wl.id());
    ui.attributeIs(TestId.AVAILABILITY, "data-waitlist-taken", String.valueOf(wl.waitlistTaken()));
    ui.click(TestId.WAITLIST_BUTTON);
    ui.click(TestId.BOOKING_CONFIRM);
    ui.attributeIs(TestId.BOOKING_RESULT, "data-booking-status", "waitlisted");
    ui.attributeIs(
        TestId.AVAILABILITY, "data-waitlist-taken", String.valueOf(wl.waitlistTaken() + 1));
  }

  /** A northwind booking by id, read as the owner. */
  static JsonNode booking(Browser browser, Seed.Event event, String id) {
    for (JsonNode b :
        browser
            .api()
            .call(
                "ava",
                "GET",
                "/orgs/" + event.orgId() + "/events/" + event.id() + "/bookings?limit=100")
            .expect(200, "list bookings")
            .json()
            .path("data")) {
      if (id.equals(b.path("id").asString())) {
        return b;
      }
    }
    throw new AssertionError("booking " + id + " not found");
  }
}
