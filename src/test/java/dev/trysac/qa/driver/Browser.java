package dev.trysac.qa.driver;

import dev.trysac.qa.api.AforoApi;
import dev.trysac.qa.bidi.ConsoleErrors;
import dev.trysac.qa.bidi.NetworkTap;
import dev.trysac.qa.components.Ui;
import dev.trysac.qa.config.QaConfig;
import java.nio.file.Path;
import org.openqa.selenium.WebDriver;

/**
 * Everything one scenario drives, injected by {@link E2eExtension}.
 *
 * @param driver the BiDi-enabled browser
 * @param network request tap and stubs (BiDi network module)
 * @param console console errors and uncaught exceptions (SPEC R10)
 * @param api the L01 API client, for seeding and checks
 * @param config the loopback SUT configuration
 * @param downloads the folder the browser saves downloads into
 */
public record Browser(
    WebDriver driver,
    NetworkTap network,
    ConsoleErrors console,
    AforoApi api,
    QaConfig config,
    Path downloads) {

  /** The waits and locators shared by the page components. */
  public Ui ui() {
    return new Ui(driver, config);
  }
}
