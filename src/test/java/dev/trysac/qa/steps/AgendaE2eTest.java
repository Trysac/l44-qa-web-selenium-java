package dev.trysac.qa.steps;

import static org.assertj.core.api.Assertions.assertThat;

import dev.trysac.qa.api.Seed;
import dev.trysac.qa.components.LoginPage;
import dev.trysac.qa.components.TestId;
import dev.trysac.qa.components.Ui;
import dev.trysac.qa.driver.Browser;
import dev.trysac.qa.driver.E2e;
import dev.trysac.qa.support.Scenario;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.regex.Pattern;
import org.junit.jupiter.api.Test;
import org.openqa.selenium.support.ui.Select;

/** Port of the vendor {@code agenda.spec.ts}: filters, date range and cursor paging. */
@E2e
class AgendaE2eTest {

  @Test
  @Scenario("E2E-005")
  void filteringByVenueAndTextNarrowsTheAgenda(Browser browser) {
    var ui = browser.ui();
    var open = Seed.event("northwindOpen");
    new LoginPage(ui).login("emma");
    new Select(ui.visible(TestId.FILTER_VENUE)).selectByValue(open.venueId());
    ui.fill(TestId.FILTER_TEXT, open.title());
    ui.click(TestId.FILTER_APPLY);
    Steps.idle(ui);
    List<String> venues = ui.attrs(TestId.EVENT_CARD, "data-venue-id");
    assertThat(venues).isNotEmpty();
    assertThat(new HashSet<>(venues)).isEqualTo(Set.of(open.venueId()));
    ui.urlMatches(Pattern.compile("[?&]q="));

    ui.fill(TestId.FILTER_TEXT, "zz-no-event-matches-this-zz");
    ui.click(TestId.FILTER_APPLY);
    ui.visible(TestId.AGENDA_EMPTY);
    ui.countIs(TestId.EVENT_CARD, 0);

    ui.click(TestId.FILTER_CLEAR);
    Steps.idle(ui);
    ui.visible(TestId.EVENT_CARD);
  }

  @Test
  @Scenario("E2E-006")
  void aDateRangeKeepsOnlyEventsThatStartInsideIt(Browser browser) {
    var ui = browser.ui();
    var open = Seed.event("northwindOpen");
    String day = open.startText().substring(0, 10);
    new LoginPage(ui).login("emma");
    ui.setValue(TestId.FILTER_FROM, day);
    ui.setValue(TestId.FILTER_TO, day);
    ui.click(TestId.FILTER_APPLY);
    Steps.idle(ui);
    ui.until(
        "agenda does not list " + open.id(),
        () -> ui.attrs(TestId.EVENT_CARD, "data-event-id").contains(open.id()));
    for (String start : ui.attrs(TestId.EVENT_CARD, "data-start")) {
      assertThat(start).startsWith(day);
    }
  }

  @Test
  @Scenario("E2E-007")
  void cursorPagingLoadsEveryEventOnceInStartOrder(Browser browser) {
    var ui = browser.ui();
    new LoginPage(ui).login("emma");
    Steps.idle(ui);
    for (int i = 0; i < 20 && isShown(ui, TestId.AGENDA_LOAD_MORE); i++) {
      int before = ui.count(TestId.EVENT_CARD);
      ui.click(TestId.AGENDA_LOAD_MORE);
      ui.until("load-more added no card", () -> ui.count(TestId.EVENT_CARD) > before);
      Steps.idle(ui);
    }
    ui.hidden(TestId.AGENDA_LOAD_MORE);
    List<String> ids = ui.attrs(TestId.EVENT_CARD, "data-event-id");
    assertThat(new HashSet<>(ids)).hasSize(ids.size());
    assertThat(ids).hasSize(Seed.memberVisibleEventCount("northwind"));
    List<String> starts = ui.attrs(TestId.EVENT_CARD, "data-start");
    List<String> sorted = new ArrayList<>(starts);
    sorted.sort(null);
    assertThat(starts).isEqualTo(sorted);
  }

  private static boolean isShown(Ui ui, String testId) {
    return ui.all(testId).stream().anyMatch(e -> e.isDisplayed());
  }
}
