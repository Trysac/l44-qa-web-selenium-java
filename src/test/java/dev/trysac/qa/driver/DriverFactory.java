package dev.trysac.qa.driver;

import dev.trysac.qa.config.QaConfig;
import java.net.MalformedURLException;
import java.nio.file.Path;
import java.time.Duration;
import java.util.Map;
import org.openqa.selenium.Capabilities;
import org.openqa.selenium.WebDriver;
import org.openqa.selenium.bidi.browsingcontext.BrowsingContext;
import org.openqa.selenium.chrome.ChromeDriver;
import org.openqa.selenium.chrome.ChromeOptions;
import org.openqa.selenium.chromium.ChromiumOptions;
import org.openqa.selenium.edge.EdgeDriver;
import org.openqa.selenium.edge.EdgeOptions;
import org.openqa.selenium.firefox.FirefoxDriver;
import org.openqa.selenium.firefox.FirefoxOptions;
import org.openqa.selenium.remote.Augmenter;
import org.openqa.selenium.remote.RemoteWebDriver;

/**
 * Starts one BiDi-enabled browser per scenario (ADR-0002): headless unless {@code HEADED=1},
 * English UI, implicit wait zero, 1280x720 viewport, downloads into a per-scenario folder.
 */
public final class DriverFactory {

  static final int WIDTH = 1280;
  static final int HEIGHT = 720;

  private DriverFactory() {}

  /** Builds the driver named by {@code BROWSER}, locally or on {@code GRID_URL}. */
  public static WebDriver start(QaConfig config, Path downloads) {
    boolean headed = "1".equals(System.getenv("HEADED"));
    Capabilities caps = options(config.browser(), headed, downloads);
    WebDriver driver;
    if (config.gridUrl().isPresent()) {
      try {
        driver =
            new Augmenter()
                .augment(new RemoteWebDriver(config.gridUrl().orElseThrow().toURL(), caps));
      } catch (MalformedURLException e) {
        throw new IllegalArgumentException("GRID_URL is not a URL", e);
      }
    } else {
      driver =
          switch (config.browser()) {
            case "edge" -> new EdgeDriver((EdgeOptions) caps);
            case "firefox" -> new FirefoxDriver((FirefoxOptions) caps);
            default -> new ChromeDriver((ChromeOptions) caps);
          };
    }
    driver.manage().timeouts().implicitlyWait(Duration.ZERO);
    new BrowsingContext(driver, driver.getWindowHandle()).setViewport(WIDTH, HEIGHT);
    return driver;
  }

  /** The capabilities for one browser; public for the unit test. */
  public static Capabilities options(String browser, boolean headed, Path downloads) {
    return switch (browser) {
      case "edge" -> chromium(new EdgeOptions(), headed, downloads);
      case "firefox" -> firefox(headed, downloads);
      default -> chromium(new ChromeOptions(), headed, downloads);
    };
  }

  private static <T extends ChromiumOptions<?>> T chromium(T o, boolean headed, Path downloads) {
    o.enableBiDi();
    if (!headed) {
      o.addArguments("--headless=new");
    }
    o.addArguments("--lang=en-US", "--window-size=" + WIDTH + "," + HEIGHT);
    o.setExperimentalOption(
        "prefs",
        Map.of(
            "intl.accept_languages",
            "en-US,en",
            "download.default_directory",
            downloads.toAbsolutePath().toString(),
            "download.prompt_for_download",
            false));
    return o;
  }

  private static FirefoxOptions firefox(boolean headed, Path downloads) {
    FirefoxOptions o = new FirefoxOptions();
    o.enableBiDi();
    if (!headed) {
      o.addArguments("-headless");
    }
    o.addPreference("intl.accept_languages", "en-US, en");
    o.addPreference("browser.download.folderList", 2);
    o.addPreference("browser.download.dir", downloads.toAbsolutePath().toString());
    o.addPreference("browser.download.useDownloadDir", true);
    return o;
  }
}
