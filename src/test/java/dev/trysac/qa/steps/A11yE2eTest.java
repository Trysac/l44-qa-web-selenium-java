package dev.trysac.qa.steps;

import static org.assertj.core.api.Assertions.assertThat;

import dev.trysac.qa.api.Seed;
import dev.trysac.qa.components.LoginPage;
import dev.trysac.qa.components.TestId;
import dev.trysac.qa.driver.Browser;
import dev.trysac.qa.driver.E2e;
import dev.trysac.qa.support.Scenario;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.Test;

/** Port of the vendor {@code a11y.spec.ts}: axe on the key pages in light and dark. */
@E2e
class A11yE2eTest {

  private record Screen(String name, String path, String ready) {}

  private static final List<Screen> SCREENS =
      List.of(
          new Screen("agenda", "/agenda", TestId.AGENDA_LIST),
          new Screen(
              "event detail", "/events/" + Seed.event("northwindOpen").id(), TestId.AVAILABILITY),
          new Screen("my bookings", "/my-bookings", TestId.MAIN),
          new Screen("staff panel", "/staff", TestId.STAFF_EVENT_SELECT),
          new Screen("manage events", "/manage/events", TestId.EVENTS_TABLE),
          new Screen("webhooks", "/webhooks", TestId.WEBHOOKS_TABLE),
          new Screen("audit", "/audit", TestId.AUDIT_TABLE));

  @Test
  @Scenario("E2E-028")
  void keyPagesHaveNoSeriousOrCriticalAxeViolationsInLightAndDark(Browser browser) {
    var ui = browser.ui();
    var driver = browser.driver();
    Map<String, List<String>> found = new LinkedHashMap<>();
    for (String scheme : List.of("light", "dark")) {
      Steps.colorScheme(driver, scheme);
      ui.open("/login");
      ui.visible(TestId.LOGIN_FORM);
      record(found, scheme + ": login", Steps.seriousViolations(driver, Steps.WCAG));
    }
    new LoginPage(ui).login("ava");
    for (String scheme : List.of("light", "dark")) {
      Steps.colorScheme(driver, scheme);
      for (Screen screen : SCREENS) {
        ui.open(screen.path());
        ui.visible(screen.ready());
        record(found, scheme + ": " + screen.name(), Steps.seriousViolations(driver, Steps.WCAG));
      }
    }
    assertThat(found).isEmpty();
  }

  private static void record(Map<String, List<String>> found, String key, List<String> v) {
    if (!v.isEmpty()) {
      found.put(key, v);
    }
  }
}
