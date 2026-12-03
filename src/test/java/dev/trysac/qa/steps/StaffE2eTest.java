package dev.trysac.qa.steps;

import static org.assertj.core.api.Assertions.assertThat;

import dev.trysac.qa.api.Seed;
import dev.trysac.qa.components.LoginPage;
import dev.trysac.qa.components.TestId;
import dev.trysac.qa.components.Ui;
import dev.trysac.qa.driver.Browser;
import dev.trysac.qa.driver.E2e;
import dev.trysac.qa.support.Scenario;
import java.util.List;
import java.util.regex.Pattern;
import org.junit.jupiter.api.Test;
import org.openqa.selenium.By;
import org.openqa.selenium.support.ui.Select;

/** Port of the vendor {@code staff.spec.ts}: check-in and the attendee CSV. */
@E2e
class StaffE2eTest {

  static final String CSV_HEADER = "bookingId,displayName,email,seats,status,createdAt,checkedInAt";

  @Test
  @Scenario("E2E-016")
  void staffChecksInAConfirmedAttendeeInsideTheWindow(Browser browser) {
    var ui = browser.ui();
    var api = browser.api();
    String eventId =
        api.publishedEvent("ava", "nw-hall", "E2E check-in rehearsal", 15, 10)
            .path("id")
            .asString();
    String bookingId =
        api.book("emma", Seed.org("northwind").id(), eventId, 1).path("id").asString();
    new LoginPage(ui).login("noah");
    ui.click(TestId.NAV_STAFF);
    ui.urlMatches(Pattern.compile("/staff(\\?.*)?$"));
    new Select(ui.visible(TestId.STAFF_EVENT_SELECT)).selectByValue(eventId);
    By row = Ui.id(TestId.ATTENDEE_ROW, "data-booking-id", bookingId);
    ui.attributeIs(row, "data-status", "confirmed");
    ui.visible(row).findElement(Ui.id(TestId.ATTENDEE_CHECK_IN)).click();
    ui.attributeIs(row, "data-status", "checked_in");
    ui.until(
        "check-in button still shown",
        () -> ui.visible(row).findElements(Ui.id(TestId.ATTENDEE_CHECK_IN)).isEmpty());
    ui.attributeIs(TestId.CHECK_IN_SUMMARY, "data-checked-in", "1");
    ui.attributeIs(TestId.CHECK_IN_SUMMARY, "data-total", "1");
  }

  @Test
  @Scenario("E2E-017")
  void theAttendeeCsvDownloadsUnchangedAndNeutralizesFormulas(Browser browser) {
    var ui = browser.ui();
    var open = Seed.event("northwindOpen");
    new LoginPage(ui).login("noah");
    ui.open("/staff");
    new Select(ui.visible(TestId.STAFF_EVENT_SELECT)).selectByValue(open.id());
    ui.click(TestId.CSV_DOWNLOAD);
    Steps.Download download = Steps.download(ui, browser.downloads(), ".csv");
    assertThat(download.name()).endsWith(".csv");
    List<String> lines = download.lines();
    assertThat(lines.get(0)).isEqualTo(CSV_HEADER);
    assertThat(lines).hasSize(1 + open.csvRows());
    String eve =
        lines.stream()
            .filter(l -> l.contains(Seed.user("eve").email()))
            .findFirst()
            .orElseThrow(() -> new AssertionError("eve is not exported"));
    assertThat(Pattern.compile(",\"?'=HYPERLINK").matcher(eve).find()).isTrue();
    assertThat(Pattern.compile(",\"?=HYPERLINK").matcher(download.text()).find()).isFalse();
  }
}
