package dev.trysac.qa.support;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.node.ArrayNode;
import tools.jackson.databind.node.ObjectNode;

/** A qa-results.v1 document: one entry per catalogue id, in catalogue order (SPEC R2). */
public final class QaResults {

  /** The file name inside a run directory. */
  public static final String FILE = "qa-results.json";

  /**
   * What describes the run as a whole.
   *
   * @param runner {@code selenium}
   * @param runnerVersion the Selenium version
   * @param sutApi the API base URL
   * @param sutWeb the web base URL
   * @param bugs the active seeded defects, empty for the control run
   * @param env free-form environment facts (Java, OS, browser)
   * @param browser the browser, also used for ids that did not run
   * @param durationS the wall time of the run in seconds
   */
  public record Run(
      String runner,
      String runnerVersion,
      String sutApi,
      String sutWeb,
      List<String> bugs,
      Map<String, String> env,
      String browser,
      double durationS) {

    public Run {
      bugs = List.copyOf(bugs);
      env = Map.copyOf(env);
    }
  }

  private final String catalog;
  private final List<ScenarioResult> scenarios;
  private final Run run;

  private QaResults(String catalog, List<ScenarioResult> scenarios, Run run) {
    this.catalog = catalog;
    this.scenarios = scenarios;
    this.run = run;
  }

  /**
   * Builds the document; ids without a recorded result become {@code not-run}.
   *
   * @throws IllegalArgumentException if a recorded id is not in the catalogue
   */
  public static QaResults of(Catalog catalog, Map<String, ScenarioResult> recorded, Run run) {
    List<String> unknown =
        recorded.keySet().stream().filter(id -> !catalog.has(id)).sorted().toList();
    if (!unknown.isEmpty()) {
      throw new IllegalArgumentException(
          "@Scenario ids not in catalogue " + catalog.version() + ": " + unknown);
    }
    List<ScenarioResult> all =
        catalog.ids().stream()
            .map(id -> recorded.getOrDefault(id, ScenarioResult.notRun(id, run.browser())))
            .toList();
    return new QaResults(catalog.version(), all, run);
  }

  /** The entries in catalogue order. */
  public List<ScenarioResult> scenarios() {
    return scenarios;
  }

  /** How many ids ran (any status but not-run). */
  public long implemented() {
    return scenarios.stream().filter(s -> s.status() != ScenarioResult.Status.NOT_RUN).count();
  }

  /** The qa-results.v1 JSON tree. */
  public JsonNode toJson() {
    ObjectNode doc = Json.MAPPER.createObjectNode();
    doc.put("schema", "qa-results.v1");
    doc.put("runner", run.runner());
    doc.put("runner_version", run.runnerVersion());
    doc.put("suite", "l42");
    doc.put("catalog", catalog);
    ObjectNode sut = doc.putObject("sut");
    sut.put("api", run.sutApi());
    sut.put("web", run.sutWeb());
    ObjectNode env = doc.putObject("env");
    new TreeMap<>(run.env()).forEach(env::put);
    ArrayNode bugs = doc.putArray("bugs_active");
    run.bugs().forEach(bugs::add);
    doc.put("duration_s", run.durationS());
    ArrayNode list = doc.putArray("scenarios");
    for (ScenarioResult s : scenarios) {
      ObjectNode e = list.addObject();
      e.put("id", s.id());
      e.put("status", s.status().json());
      e.put("duration_ms", s.durationMs());
      e.put("retries", s.retries());
      e.put("browser", s.browser());
    }
    return doc;
  }

  /**
   * Validates the document and writes {@code qa-results.json} into the run directory.
   *
   * @return the written file
   * @throws SchemaException if the document breaks the schema; nothing is written then
   */
  public Path write(Path runDir, SchemaValidator schemas) {
    JsonNode doc = toJson();
    schemas.validate("qa-results", doc);
    try {
      Files.createDirectories(runDir);
      Path file = runDir.resolve(FILE);
      Files.writeString(
          file, Json.MAPPER.writerWithDefaultPrettyPrinter().writeValueAsString(doc) + "\n");
      return file;
    } catch (IOException e) {
      throw new UncheckedIOException("cannot write " + runDir.resolve(FILE), e);
    }
  }
}
