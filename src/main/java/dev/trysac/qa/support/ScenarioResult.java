package dev.trysac.qa.support;

import java.util.Locale;

/**
 * One entry of the {@code scenarios} array of qa-results.v1.
 *
 * @param id the catalogue id
 * @param status the outcome
 * @param durationMs the test execution time in milliseconds
 * @param retries always 0 in v1: the suite does not retry (ADR-0007)
 * @param browser the browser the scenario ran on
 */
public record ScenarioResult(
    String id, Status status, long durationMs, int retries, String browser) {

  /** The outcomes allowed by the schema. */
  public enum Status {
    PASSED,
    FAILED,
    SKIPPED,
    NOT_RUN;

    /** The schema spelling, such as {@code not-run}. */
    public String json() {
      return name().toLowerCase(Locale.ROOT).replace('_', '-');
    }
  }

  public ScenarioResult {
    if (durationMs < 0 || retries < 0) {
      throw new IllegalArgumentException(id + ": duration and retries must not be negative");
    }
  }

  /** The entry for a catalogue id that did not run. */
  public static ScenarioResult notRun(String id, String browser) {
    return new ScenarioResult(id, Status.NOT_RUN, 0, 0, browser);
  }
}
