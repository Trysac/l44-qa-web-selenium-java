package dev.trysac.qa.steps;

import static org.assertj.core.api.Assertions.assertThat;

import dev.trysac.qa.api.Seed;
import dev.trysac.qa.components.LoginPage;
import dev.trysac.qa.components.TestId;
import dev.trysac.qa.components.Ui;
import dev.trysac.qa.driver.Browser;
import dev.trysac.qa.driver.E2e;
import dev.trysac.qa.support.Scenario;
import java.time.Duration;
import java.util.List;
import java.util.regex.Pattern;
import org.junit.jupiter.api.Test;
import org.openqa.selenium.By;
import org.openqa.selenium.Keys;
import org.openqa.selenium.WebElement;
import org.openqa.selenium.support.ui.Select;

/** Port of the vendor {@code owner.spec.ts}: venues, events, webhooks, deliveries, audit. */
@E2e
class OwnerE2eTest {

  private static final Seed.Event OPEN = Seed.event("northwindOpen");
  private static final Pattern SECRET = Pattern.compile("whsec_[0-9a-f]+");
  private static final Duration DELIVERY = Duration.ofSeconds(15);

  @Test
  @Scenario("E2E-018")
  void theOwnerCreatesAVenue(Browser browser) {
    var ui = browser.ui();
    new LoginPage(ui).login("ava");
    ui.click(TestId.NAV_MANAGE_VENUES);
    ui.urlMatches(Pattern.compile("/manage/venues$"));
    ui.visible(TestId.VENUES_TABLE);
    int before = ui.count(TestId.VENUE_ROW);
    ui.click(TestId.NEW_VENUE);
    ui.fill(TestId.VENUE_FIELD_NAME, "E2E Rooftop");
    ui.fill(TestId.VENUE_FIELD_ADDRESS, "1 Test Street, Toronto");
    new Select(ui.visible(TestId.VENUE_FIELD_TIMEZONE)).selectByValue("America/Toronto");
    ui.click(TestId.VENUE_FORM_SUBMIT);
    ui.countIs(TestId.VENUE_ROW, before + 1);
    assertThat(ui.all(TestId.VENUE_ROW).stream().filter(r -> r.getText().contains("E2E Rooftop")))
        .hasSize(1);
  }

  @Test
  @Scenario("E2E-019")
  void theOwnerCreatesADraftEventAndPublishesIt(Browser browser) {
    var ui = browser.ui();
    String title = "E2E Launch Night";
    new LoginPage(ui).login("ava");
    ui.click(TestId.NAV_MANAGE_EVENTS);
    ui.urlMatches(Pattern.compile("/manage/events$"));
    ui.click(TestId.NEW_EVENT);
    ui.fill(TestId.EVENT_FIELD_TITLE, title);
    new Select(ui.visible(TestId.EVENT_FIELD_VENUE)).selectByValue(Seed.venue("nw-hall").id());
    ui.setValue(TestId.EVENT_FIELD_START, "2027-03-20T18:00");
    ui.setValue(TestId.EVENT_FIELD_END, "2027-03-20T20:00");
    ui.fill(TestId.EVENT_FIELD_CAPACITY, "30");
    WebElement waitlist = ui.visible(TestId.EVENT_FIELD_WAITLIST);
    if (!waitlist.isSelected()) {
      waitlist.click();
    }
    ui.click(TestId.EVENT_FORM_SUBMIT);
    WebElement created = row(ui, TestId.EVENT_ROW, title);
    ui.until("created event is not a draft", () -> "draft".equals(status(created)));
    created.findElement(Ui.id(TestId.EVENT_PUBLISH)).click();
    ui.until("created event is not published", () -> "published".equals(status(created)));
    ui.click(TestId.NAV_AGENDA);
    ui.fill(TestId.FILTER_TEXT, title);
    ui.click(TestId.FILTER_APPLY);
    ui.countIs(TestId.EVENT_CARD, 1);
    ui.attributeIs(TestId.EVENT_CARD, "data-status", "published");
  }

  @Test
  @Scenario("E2E-020")
  void theOwnerCancelsAnEventAfterConfirming(Browser browser) {
    var ui = browser.ui();
    new LoginPage(ui).login("ava");
    ui.open("/manage/events");
    By target = Ui.id(TestId.EVENT_ROW, "data-event-id", OPEN.id());
    ui.visible(target).findElement(Ui.id(TestId.EVENT_CANCEL)).click();
    ui.visible(TestId.CONFIRM_DIALOG);
    ui.click(TestId.CONFIRM_ACCEPT);
    ui.attributeIs(target, "data-status", "cancelled");
    ui.until(
        "cancel button still shown",
        () -> ui.visible(target).findElements(Ui.id(TestId.EVENT_CANCEL)).isEmpty());
    String status =
        browser
            .api()
            .call("ava", "GET", "/orgs/" + OPEN.orgId() + "/events/" + OPEN.id())
            .expect(200, "get event")
            .json()
            .path("status")
            .asString();
    assertThat(status).isEqualTo("cancelled");
  }

  @Test
  @Scenario("E2E-021")
  void aNewWebhookShowsItsSigningSecretExactlyOnce(Browser browser) {
    var ui = browser.ui();
    new LoginPage(ui).login("ava");
    ui.click(TestId.NAV_WEBHOOKS);
    ui.urlMatches(Pattern.compile("/webhooks$"));
    ui.visible(TestId.WEBHOOKS_TABLE);
    int before = ui.count(TestId.WEBHOOK_ROW);
    ui.click(TestId.NEW_WEBHOOK);
    ui.fill(TestId.WEBHOOK_FIELD_URL, "http://127.0.0.1:29101/hooks/e2e");
    WebElement first =
        ui.visible(TestId.WEBHOOK_FIELD_EVENTS)
            .findElements(By.cssSelector("input[type=checkbox]"))
            .get(0);
    if (!first.isSelected()) {
      first.click();
    }
    ui.click(TestId.WEBHOOK_FORM_SUBMIT);
    ui.until(
        "no signing secret shown",
        () -> SECRET.matcher(ui.visible(TestId.WEBHOOK_SECRET).getText()).find());
    ui.countIs(TestId.WEBHOOK_ROW, before + 1);
    ui.reload();
    ui.visible(TestId.WEBHOOKS_TABLE);
    ui.countIs(TestId.WEBHOOK_ROW, before + 1);
    ui.countIs(TestId.WEBHOOK_SECRET, 0);
    String text = (String) ui.js("return document.body.innerText;");
    assertThat(SECRET.matcher(text).find()).as("the secret is shown again").isFalse();
  }

  @Test
  @Scenario("E2E-022")
  void deliveriesOfAWebhookAreListedAndCanBeRedelivered(Browser browser) {
    var ui = browser.ui();
    browser.api().book("emma", OPEN.orgId(), OPEN.id(), 1);
    new LoginPage(ui).login("ava");
    ui.open("/webhooks");
    ui.visible(Ui.id(TestId.WEBHOOK_ROW, "data-webhook-id", Seed.webhook("northwind")))
        .findElement(Ui.id(TestId.WEBHOOK_DELIVERIES_LINK))
        .click();
    By confirmed = Ui.id(TestId.DELIVERY_ROW, "data-event-type", "booking.confirmed");
    WebElement first =
        ui.await(
            "no booking.confirmed delivery",
            DELIVERY,
            () -> {
              ui.reload();
              ui.visible(TestId.DELIVERIES_TABLE);
              List<WebElement> rows = browser.driver().findElements(confirmed);
              return rows.isEmpty() ? null : rows.get(0);
            });
    String deliveryId = first.getDomAttribute("data-delivery-id");
    int attempts = Integer.parseInt(first.getDomAttribute("data-attempts"));
    By delivery = Ui.id(TestId.DELIVERY_ROW, "data-delivery-id", deliveryId);
    ui.visible(delivery).findElement(Ui.id(TestId.DELIVERY_REDELIVER)).click();
    ui.visible(TestId.TOAST);
    ui.until(
        "redelivery did not add an attempt",
        DELIVERY,
        () -> {
          ui.reload();
          return Integer.parseInt(ui.visible(delivery).getDomAttribute("data-attempts")) > attempts;
        });
  }

  @Test
  @Scenario("E2E-023")
  void theAuditLogRecordsABookingWithItsResourceId(Browser browser) {
    var ui = browser.ui();
    String bookingId = browser.api().book("emma", OPEN.orgId(), OPEN.id(), 1).path("id").asString();
    new LoginPage(ui).login("ava");
    ui.click(TestId.NAV_AUDIT);
    ui.urlMatches(Pattern.compile("/audit(\\?.*)?$"));
    ui.fill(TestId.AUDIT_FILTER_ACTION, "booking.create");
    ui.visible(TestId.AUDIT_FILTER_ACTION).sendKeys(Keys.ENTER);
    By entry = Ui.id(TestId.AUDIT_ROW, "data-resource-id", bookingId);
    ui.attributeIs(entry, "data-action", "booking.create");
    ui.attributeIs(entry, "data-actor-id", Seed.user("emma").id());
    ui.until(
        "audit rows other than booking.create remain",
        () ->
            ui.attrs(TestId.AUDIT_ROW, "data-action").stream().allMatch("booking.create"::equals));
  }

  private static WebElement row(Ui ui, String testId, String text) {
    return ui.await(
        "no " + testId + " with " + text,
        () ->
            ui.all(testId).stream()
                .filter(r -> r.getText().contains(text))
                .findFirst()
                .orElse(null));
  }

  private static String status(WebElement row) {
    return row.getDomAttribute("data-status");
  }
}
