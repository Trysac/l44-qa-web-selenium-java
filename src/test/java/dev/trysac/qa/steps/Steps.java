package dev.trysac.qa.steps;

import com.deque.html.axecore.results.Results;
import com.deque.html.axecore.results.Rule;
import com.deque.html.axecore.selenium.AxeBuilder;
import dev.trysac.qa.components.TestId;
import dev.trysac.qa.components.Ui;
import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Duration;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.regex.Pattern;
import java.util.stream.Stream;
import org.openqa.selenium.WebDriver;
import org.openqa.selenium.WebElement;
import org.openqa.selenium.chromium.HasCdp;

/** Waits and probes the scenarios share; the page components hold the screen-specific ones. */
final class Steps {

  /** RFC 4122 UUID, any version. */
  static final Pattern UUID =
      Pattern.compile("^[0-9a-f]{8}-[0-9a-f]{4}-[0-9a-f]{4}-[0-9a-f]{4}-[0-9a-f]{12}$");

  /** The WCAG tags L42 runs axe with. */
  static final List<String> WCAG = List.of("wcag2a", "wcag2aa", "wcag21a", "wcag21aa", "wcag22aa");

  private Steps() {}

  /** The agenda finished loading ({@code aria-busy=false}). */
  static void idle(Ui ui) {
    ui.attributeIs(TestId.AGENDA_LIST, "aria-busy", "false");
  }

  /** Emulates {@code prefers-color-scheme} through CDP (Selenium has no BiDi command for it). */
  static void colorScheme(WebDriver driver, String scheme) {
    ((HasCdp) driver)
        .executeCdpCommand(
            "Emulation.setEmulatedMedia",
            Map.of("features", List.of(Map.of("name", "prefers-color-scheme", "value", scheme))));
  }

  /** axe violations of impact serious or critical, as {@code rule: target} lines. */
  static List<String> seriousViolations(WebDriver driver, List<String> tags) {
    Results results = new AxeBuilder().withTags(tags).analyze(driver);
    List<String> out = new ArrayList<>();
    for (Rule rule : results.getViolations()) {
      String impact = rule.getImpact();
      if ("serious".equals(impact) || "critical".equals(impact)) {
        out.add(rule.getId() + " (" + impact + "): " + rule.getNodes().size() + " node(s)");
      }
    }
    return out;
  }

  /** The {@code <html>} attribute, e.g. {@code lang} or {@code data-theme}. */
  static String html(Ui ui, String attribute) {
    return (String) ui.js("return document.documentElement.getAttribute(arguments[0]);", attribute);
  }

  /** The button inside {@code container} whose visible text is exactly {@code text}. */
  static WebElement buttonNamed(Ui ui, WebElement container, String text) {
    return ui.await(
        "no button named " + text,
        () ->
            container.findElements(org.openqa.selenium.By.cssSelector("button")).stream()
                .filter(b -> b.getText().trim().equals(text))
                .findFirst()
                .orElse(null));
  }

  /** Waits for a finished download ending in {@code suffix} and returns its text. */
  static Download download(Ui ui, Path dir, String suffix) {
    Path file =
        ui.await(
            "no " + suffix + " download in " + dir,
            () -> {
              try (Stream<Path> files = Files.list(dir)) {
                List<Path> all = files.toList();
                if (all.stream().anyMatch(p -> p.toString().endsWith(".crdownload"))) {
                  return null;
                }
                return all.stream()
                    .filter(p -> p.getFileName().toString().endsWith(suffix))
                    .findFirst()
                    .orElse(null);
              } catch (IOException e) {
                throw new UncheckedIOException(e);
              }
            });
    try {
      return new Download(
          file.getFileName().toString(), Files.readString(file, StandardCharsets.UTF_8));
    } catch (IOException e) {
      throw new UncheckedIOException(e);
    }
  }

  /** A saved download. */
  record Download(String name, String text) {
    /** CRLF lines without the trailing empty one. */
    List<String> lines() {
      return List.of(text.replaceAll("\r\n$", "").split("\r\n", -1));
    }
  }

  /** The real availability poll interval of L09 is 10 s; one poll fits in this window. */
  static final Duration ONE_POLL = Duration.ofSeconds(16);
}
