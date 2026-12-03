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

/** Port of the vendor {@code bookings.spec.ts}: My bookings and role-based navigation. */
@E2e
class BookingsE2eTest {

  @Test
  @Scenario("E2E-014")
  void aMemberCancelsAnOwnBookingFromMyBookings(Browser browser) {
    var ui = browser.ui();
    var open = Seed.event("northwindOpen");
    String bookingId = browser.api().book("emma", open.orgId(), open.id(), 1).path("id").asString();
    new LoginPage(ui).login("emma");
    ui.click(TestId.NAV_MY_BOOKINGS);
    ui.urlMatches(Pattern.compile("/my-bookings$"));
    By row = Ui.id(TestId.BOOKING_ROW, "data-booking-id", bookingId);
    ui.attributeIs(row, "data-status", "confirmed");
    ui.visible(row).findElement(Ui.id(TestId.BOOKING_CANCEL)).click();
    assertThat(ui.visible(TestId.CONFIRM_DIALOG).getAriaRole()).isEqualTo("alertdialog");
    ui.click(TestId.CONFIRM_ACCEPT);
    ui.attributeIs(row, "data-status", "cancelled");
    ui.visible(TestId.TOAST);
  }

  @Test
  @Scenario("E2E-015")
  void navigationFollowsTheRoleInTheCurrentOrganization(Browser browser) {
    var ui = browser.ui();
    new LoginPage(ui).login("emma");
    ui.visible(TestId.NAV_AGENDA);
    ui.visible(TestId.NAV_MY_BOOKINGS);
    ui.roleKnown();
    for (String id :
        List.of(
            TestId.NAV_STAFF,
            TestId.NAV_MANAGE_EVENTS,
            TestId.NAV_MANAGE_VENUES,
            TestId.NAV_WEBHOOKS,
            TestId.NAV_AUDIT)) {
      ui.countIs(id, 0);
    }
    ui.open("/audit");
    ui.attributeIs(TestId.PROBLEM_ALERT, "data-problem-code", "forbidden");
    ui.countIs(TestId.AUDIT_TABLE, 0);
    ui.click(TestId.LOGOUT);
    ui.urlMatches(Pattern.compile("/login(\\?.*)?$"));
    ui.visible(TestId.LOGIN_FORM);
    new LoginPage(ui).login("noah");
    ui.visible(TestId.NAV_STAFF);
    ui.countIs(TestId.NAV_MANAGE_EVENTS, 0);
  }
}
