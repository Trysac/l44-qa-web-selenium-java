package dev.trysac.qa.steps;

import static org.assertj.core.api.Assertions.assertThat;

import dev.trysac.qa.api.Seed;
import dev.trysac.qa.components.EventPage;
import dev.trysac.qa.components.LoginPage;
import dev.trysac.qa.driver.Browser;
import dev.trysac.qa.driver.E2e;
import org.junit.jupiter.api.Test;

/** T3 smoke: the driver, guard, BiDi tap and page components work against the running SUT. */
@E2e
class SmokeE2eTest {

  @Test
  void aMemberSignsInAndOpensAnEvent(Browser browser) {
    var ui = browser.ui();
    new LoginPage(ui).login("ava");
    var event = new EventPage(ui).open(Seed.event("northwindOpen").id());
    assertThat(event.seatsAvailable()).isNotNegative();
    assertThat(browser.network().requests(dev.trysac.qa.bidi.NetworkTap.availability()))
        .isNotEmpty();
  }
}
