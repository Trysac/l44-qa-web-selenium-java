package dev.trysac.qa.driver;

import static org.assertj.core.api.Assertions.assertThat;

import java.nio.file.Path;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.Test;
import org.openqa.selenium.Capabilities;

class DriverFactoryTest {

  private static final Path DOWNLOADS = Path.of("target", "downloads", "x");

  @Test
  void chromeIsHeadlessEnglishAndBidi() {
    Capabilities caps = DriverFactory.options("chrome", false, DOWNLOADS);
    assertThat(caps.getBrowserName()).isEqualTo("chrome");
    assertThat(caps.getCapability("webSocketUrl")).isEqualTo(true);
    @SuppressWarnings("unchecked")
    var chrome = (Map<String, Object>) caps.getCapability("goog:chromeOptions");
    assertThat((List<Object>) chrome.get("args")).contains("--headless=new", "--lang=en-US");
    @SuppressWarnings("unchecked")
    var prefs = (Map<String, Object>) chrome.get("prefs");
    assertThat(prefs)
        .containsEntry("intl.accept_languages", "en-US,en")
        .containsEntry("download.default_directory", DOWNLOADS.toAbsolutePath().toString());
  }

  @Test
  void headedDropsTheHeadlessFlag() {
    @SuppressWarnings("unchecked")
    var chrome =
        (Map<String, Object>)
            DriverFactory.options("chrome", true, DOWNLOADS).getCapability("goog:chromeOptions");
    assertThat((List<Object>) chrome.get("args")).doesNotContain("--headless=new");
  }

  @Test
  void edgeAndFirefoxAreBidiToo() {
    assertThat(DriverFactory.options("edge", false, DOWNLOADS).getBrowserName())
        .isEqualTo("MicrosoftEdge");
    Capabilities ff = DriverFactory.options("firefox", false, DOWNLOADS);
    assertThat(ff.getBrowserName()).isEqualTo("firefox");
    assertThat(ff.getCapability("webSocketUrl")).isEqualTo(true);
  }
}
