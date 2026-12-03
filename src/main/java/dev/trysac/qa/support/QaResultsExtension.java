package dev.trysac.qa.support;

import dev.trysac.qa.config.QaConfig;
import java.nio.file.Path;
import java.util.Map;
import java.util.Optional;
import java.util.concurrent.ConcurrentHashMap;
import java.util.regex.Pattern;
import org.junit.jupiter.api.extension.AfterAllCallback;
import org.junit.jupiter.api.extension.AfterTestExecutionCallback;
import org.junit.jupiter.api.extension.BeforeTestExecutionCallback;
import org.junit.jupiter.api.extension.ExtensionContext;
import org.junit.jupiter.api.extension.TestWatcher;
import org.openqa.selenium.BuildInfo;

/**
 * Records the outcome of every {@link Scenario} method and writes {@code
 * <results>/selenium/<run>/qa-results.json} after each test class (SPEC R2). The recorder lives in
 * the root context, so each write is a cumulative snapshot of the whole run.
 */
public final class QaResultsExtension
    implements BeforeTestExecutionCallback,
        AfterTestExecutionCallback,
        TestWatcher,
        AfterAllCallback {

  /** JUnit configuration parameter: the results root, {@code results} by default. */
  public static final String RESULTS_DIR = "qa.results.dir";

  /**
   * JUnit configuration parameter: the run name; defaults to {@code QA_RUN}, then {@code local}.
   */
  public static final String RUN = "qa.results.run";

  private static final Pattern RUN_NAME = Pattern.compile("[A-Za-z0-9][A-Za-z0-9._-]*");

  /** JUnit configuration parameter: the catalogue directory, {@code qa} by default. */
  public static final String QA_DIR = "qa.dir";

  private static final String RUNNER = "selenium";
  private static final ExtensionContext.Namespace NS =
      ExtensionContext.Namespace.create(QaResultsExtension.class);

  /** Results of the whole run, shared by every test class. */
  static final class Recorder {
    final long startedNanos = System.nanoTime();
    final Map<String, ScenarioResult> results = new ConcurrentHashMap<>();
  }

  private static final String SUPPRESSED = "suppressed";

  /**
   * Stops the run from writing qa-results (SPEC R6): a run whose SUT build does not carry the
   * expected defects must leave no file the scoreboard could score.
   *
   * @param reason printed instead of the results path
   */
  public static void suppressResults(ExtensionContext context, String reason) {
    context.getRoot().getStore(NS).put(SUPPRESSED, reason);
  }

  private static Recorder recorder(ExtensionContext context) {
    return context
        .getRoot()
        .getStore(NS)
        .computeIfAbsent(Recorder.class, k -> new Recorder(), Recorder.class);
  }

  private static Optional<String> scenarioId(ExtensionContext context) {
    return context.getTestMethod().map(m -> m.getAnnotation(Scenario.class)).map(Scenario::value);
  }

  @Override
  public void beforeTestExecution(ExtensionContext context) {
    recorder(context);
    context.getStore(NS).put("start", System.nanoTime());
  }

  @Override
  public void afterTestExecution(ExtensionContext context) {
    Long start = context.getStore(NS).get("start", Long.class);
    if (start != null) {
      context.getStore(NS).put("ms", (System.nanoTime() - start) / 1_000_000);
    }
  }

  @Override
  public void testSuccessful(ExtensionContext context) {
    record(context, ScenarioResult.Status.PASSED);
  }

  @Override
  public void testFailed(ExtensionContext context, Throwable cause) {
    record(context, ScenarioResult.Status.FAILED);
  }

  @Override
  public void testAborted(ExtensionContext context, Throwable cause) {
    record(context, ScenarioResult.Status.SKIPPED);
  }

  @Override
  public void testDisabled(ExtensionContext context, Optional<String> reason) {
    record(context, ScenarioResult.Status.SKIPPED);
  }

  private void record(ExtensionContext context, ScenarioResult.Status status) {
    scenarioId(context)
        .ifPresent(id -> {
          Long ms = context.getStore(NS).get("ms", Long.class);
          String browser = QaConfig.fromEnvironment().browser();
          recorder(context)
              .results
              .put(id, new ScenarioResult(id, status, ms == null ? 0 : ms, 0, browser));
        });
  }

  @Override
  public void afterAll(ExtensionContext context) {
    String suppressed = context.getRoot().getStore(NS).get(SUPPRESSED, String.class);
    if (suppressed != null) {
      System.err.println("qa-results not written: " + suppressed);
      return;
    }
    Recorder rec = recorder(context);
    QaConfig config = QaConfig.fromEnvironment();
    Path qa = Path.of(context.getConfigurationParameter(QA_DIR).orElse("qa"));
    String run =
        context
            .getConfigurationParameter(RUN)
            .or(() -> Optional.ofNullable(System.getenv("QA_RUN")).filter(s -> !s.isBlank()))
            .orElse("local");
    if (!RUN_NAME.matcher(run).matches()) {
      throw new IllegalArgumentException(
          "run name must match "
              + RUN_NAME.pattern()
              + " (it names a folder under results/): "
              + run);
    }
    Path dir = Path.of(context.getConfigurationParameter(RESULTS_DIR).orElse("results"));
    double seconds = (System.nanoTime() - rec.startedNanos) / 1e9;
    QaResults.of(
            Catalog.load(qa),
            Map.copyOf(rec.results),
            new QaResults.Run(
                RUNNER,
                new BuildInfo().getReleaseLabel(),
                config.apiUrl().toString(),
                config.webUrl().toString(),
                config.bugs(),
                Map.of(
                    "java", System.getProperty("java.version"),
                    "os", System.getProperty("os.name"),
                    "web", config.web(),
                    "browser", config.browser()),
                config.browser(),
                Math.round(seconds * 1000) / 1000.0))
        .write(dir.resolve(RUNNER).resolve(run), new SchemaValidator(qa.resolve("schemas")));
  }
}
