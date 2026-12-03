package dev.trysac.qa.driver;

import dev.trysac.qa.api.AforoApi;
import dev.trysac.qa.bidi.ConsoleErrors;
import dev.trysac.qa.bidi.NetworkTap;
import dev.trysac.qa.config.QaConfig;
import dev.trysac.qa.support.QaResultsExtension;
import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Optional;
import java.util.UUID;
import org.junit.jupiter.api.extension.AfterEachCallback;
import org.junit.jupiter.api.extension.BeforeEachCallback;
import org.junit.jupiter.api.extension.ExtensionContext;
import org.junit.jupiter.api.extension.ParameterContext;
import org.junit.jupiter.api.extension.ParameterResolver;
import org.openqa.selenium.WebDriver;

/**
 * Gives each scenario a fresh browser, checks the SUT build once per run (SPEC R6), resets the API
 * data and fails the scenario on unexpected browser errors (SPEC R10).
 */
public final class E2eExtension
    implements BeforeEachCallback, AfterEachCallback, ParameterResolver {

  private static final ExtensionContext.Namespace NS =
      ExtensionContext.Namespace.create(E2eExtension.class);
  private static final String GUARD = "guard";
  private static final String BROWSER = "browser";

  @Override
  public void beforeEach(ExtensionContext context) {
    var root = context.getRoot().getStore(NS);
    String failed = root.get(GUARD, String.class);
    if (failed != null && !failed.isEmpty()) {
      throw new IllegalStateException(failed);
    }
    WebDriver driver = null;
    try {
      QaConfig config = QaConfig.fromEnvironment();
      Path downloads = downloads();
      driver = DriverFactory.start(config, downloads);
      if (failed == null) {
        Optional<String> mismatch = DefectGuard.check(driver, config);
        root.put(GUARD, mismatch.orElse(""));
        if (mismatch.isPresent()) {
          throw new IllegalStateException(mismatch.get());
        }
      }
      var browser =
          new Browser(
              driver,
              new NetworkTap(driver),
              new ConsoleErrors(driver),
              new AforoApi(config),
              config,
              downloads);
      context.getStore(NS).put(BROWSER, browser);
      browser.api().reset();
    } catch (RuntimeException | Error e) {
      // A setup failure (SUT down, driver or reset error) says nothing about a seeded defect:
      // writing
      // results would score the outage as a detection, so the run keeps none.
      QaResultsExtension.suppressResults(context, "scenario setup failed: " + e.getMessage());
      if (driver != null && context.getStore(NS).get(BROWSER) == null) {
        driver.quit();
      }
      throw e;
    }
  }

  @Override
  public void afterEach(ExtensionContext context) {
    Browser browser = context.getStore(NS).remove(BROWSER, Browser.class);
    if (browser == null) {
      return;
    }
    try {
      browser.console().assertClean();
    } finally {
      try {
        browser.network().close();
        browser.console().close();
      } finally {
        browser.driver().quit();
      }
    }
  }

  @Override
  public boolean supportsParameter(ParameterContext parameter, ExtensionContext context) {
    return parameter.getParameter().getType() == Browser.class;
  }

  @Override
  public Object resolveParameter(ParameterContext parameter, ExtensionContext context) {
    return context.getStore(NS).get(BROWSER, Browser.class);
  }

  private static Path downloads() {
    try {
      return Files.createDirectories(
          Path.of("target", "downloads", UUID.randomUUID().toString()).toAbsolutePath());
    } catch (IOException e) {
      throw new UncheckedIOException(e);
    }
  }
}
