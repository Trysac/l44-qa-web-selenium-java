package dev.trysac.qa.support;

import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.platform.engine.discovery.DiscoverySelectors.selectClass;

import dev.trysac.qa.support.fixtures.ScenarioFixtures;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.HashMap;
import java.util.Map;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.junit.platform.testkit.engine.EngineTestKit;
import tools.jackson.databind.JsonNode;

class QaResultsExtensionTest {

  private static Map<String, String> statuses(JsonNode doc) {
    Map<String, String> out = new HashMap<>();
    doc.get("scenarios").forEach(s -> out.put(s.get("id").asString(), s.get("status").asString()));
    return out;
  }

  @Test
  void writesOneEntryPerCatalogueIdWithTheOutcomeOfEachScenario(@TempDir Path dir)
      throws Exception {
    EngineTestKit.engine("junit-jupiter")
        .configurationParameter(QaResultsExtension.RESULTS_DIR, dir.toString())
        .configurationParameter(QaResultsExtension.RUN, "control")
        .selectors(
            selectClass(ScenarioFixtures.Sample.class), selectClass(ScenarioFixtures.Second.class))
        .execute();

    Path file = dir.resolve("selenium/control/qa-results.json");
    JsonNode doc = Json.MAPPER.readTree(Files.readString(file));
    new SchemaValidator(Path.of("qa/schemas")).validate("qa-results", doc);
    assertThat(doc.get("runner").asString()).isEqualTo("selenium");
    assertThat(doc.get("runner_version").asString()).isNotBlank();
    assertThat(doc.get("scenarios")).hasSize(40);
    assertThat(statuses(doc))
        .containsEntry("E2E-001", "passed")
        .containsEntry("E2E-002", "failed")
        .containsEntry("E2E-003", "skipped")
        .containsEntry("E2E-004", "skipped")
        .containsEntry("R7-012", "passed")
        .containsEntry("E2E-005", "not-run");
  }

  @Test
  void anUnknownIdFailsTheRunInsteadOfWritingResults(@TempDir Path dir) {
    var results =
        EngineTestKit.engine("junit-jupiter")
            .configurationParameter(QaResultsExtension.RESULTS_DIR, dir.toString())
            .configurationParameter(QaResultsExtension.RUN, "bad")
            .selectors(selectClass(ScenarioFixtures.Unknown.class))
            .execute();
    results.containerEvents().assertStatistics(stats -> stats.failed(1));
    assertThat(dir.resolve("selenium/bad/qa-results.json")).doesNotExist();
  }

  @Test
  void aRunNameThatLeavesTheResultsDirFailsTheRunInsteadOfWriting(@TempDir Path dir) {
    Path results = dir.resolve("results");
    var run =
        EngineTestKit.engine("junit-jupiter")
            .configurationParameter(QaResultsExtension.RESULTS_DIR, results.toString())
            .configurationParameter(QaResultsExtension.RUN, "../../escaped")
            .selectors(selectClass(ScenarioFixtures.Sample.class))
            .execute();
    run.containerEvents().assertStatistics(stats -> stats.failed(1));
    assertThat(dir.resolve("escaped/qa-results.json")).doesNotExist();
    assertThat(results.resolve("escaped/qa-results.json")).doesNotExist();
  }

  @Test
  void aSuppressedRunWritesNoResults(@TempDir Path dir) {
    var results =
        EngineTestKit.engine("junit-jupiter")
            .configurationParameter(QaResultsExtension.RESULTS_DIR, dir.toString())
            .configurationParameter(QaResultsExtension.RUN, "B11")
            .selectors(selectClass(ScenarioFixtures.Suppressed.class))
            .execute();
    results.testEvents().assertStatistics(stats -> stats.succeeded(1));
    assertThat(dir.resolve("selenium/B11/qa-results.json")).doesNotExist();
  }
}
