package dev.trysac.qa.bidi;

import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.regex.Pattern;
import org.openqa.selenium.WebDriver;
import org.openqa.selenium.bidi.log.LogLevel;
import org.openqa.selenium.bidi.module.LogInspector;

/**
 * SPEC R10: collects browser errors through BiDi {@code log.entryAdded} (console entries at level
 * error and uncaught JavaScript exceptions). A scenario allow-lists the noise its own fault
 * injection causes; anything else fails it.
 */
public final class ConsoleErrors implements AutoCloseable {

  private final LogInspector inspector;
  private final List<String> errors = new CopyOnWriteArrayList<>();
  private final List<Pattern> allowed = new CopyOnWriteArrayList<>();

  public ConsoleErrors(WebDriver driver) {
    inspector = new LogInspector(driver);
    inspector.onConsoleEntry(e -> {
      if (e.getLevel() == LogLevel.ERROR) {
        errors.add("console.error: " + e.getText());
      }
    });
    inspector.onJavaScriptException(e -> errors.add("uncaught: " + e.getText()));
  }

  /** Allow-lists errors whose text matches (find, not full match) one of the patterns. */
  public void allow(String... regexes) {
    for (String r : regexes) {
      allowed.add(Pattern.compile(r));
    }
  }

  /** Every error seen so far, allowed or not. */
  public List<String> all() {
    return List.copyOf(errors);
  }

  /** Errors no allow-list entry matches. */
  public List<String> unexpected() {
    List<String> out = new ArrayList<>();
    for (String e : errors) {
      if (allowed.stream().noneMatch(p -> p.matcher(e).find())) {
        out.add(e);
      }
    }
    return out;
  }

  /** Fails when an unexpected error was logged. */
  public void assertClean() {
    List<String> bad = unexpected();
    if (!bad.isEmpty()) {
      throw new AssertionError("unexpected browser errors (SPEC R10): " + bad);
    }
  }

  @Override
  public void close() {
    inspector.close();
  }
}
