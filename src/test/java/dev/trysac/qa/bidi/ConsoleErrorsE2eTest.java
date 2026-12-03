package dev.trysac.qa.bidi;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import dev.trysac.qa.driver.Browser;
import dev.trysac.qa.driver.E2e;
import org.junit.jupiter.api.Test;
import org.openqa.selenium.JavascriptExecutor;

/**
 * SPEC R10 (F008) on a real browser: a console error and an uncaught exception reach {@link
 * ConsoleErrors} over BiDi and fail the check, and an allow-list clears them. Not a catalogue
 * scenario, so it carries no {@code @Scenario} and stays out of qa-results.
 */
@E2e
class ConsoleErrorsE2eTest {

  @Test
  void browserErrorsFailTheCheckUnlessAllowListed(Browser browser) {
    var ui = browser.ui();
    var console = browser.console();
    ui.open("/login");
    ((JavascriptExecutor) browser.driver())
        .executeScript(
            "console.error('r10 probe console');"
                + "setTimeout(() => { throw new Error('r10 probe uncaught'); }, 0);");
    ui.until("fewer than two probe errors logged", () -> console.all().size() >= 2);

    assertThatThrownBy(console::assertClean)
        .isInstanceOf(AssertionError.class)
        .hasMessageContaining("r10 probe console")
        .hasMessageContaining("r10 probe uncaught");

    console.allow("r10 probe");
    assertThat(console.unexpected()).isEmpty();
  }
}
