package dev.trysac.qa.support;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import dev.trysac.qa.support.ScenarioResult.Status;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import tools.jackson.databind.JsonNode;

class QaResultsTest {

  private static final Catalog CATALOG = Catalog.load(Path.of("qa"));
  private static final SchemaValidator SCHEMAS = new SchemaValidator(Path.of("qa/schemas"));

  private static QaResults results(Map<String, ScenarioResult> recorded) {
    return QaResults.of(
        CATALOG,
        recorded,
        new QaResults.Run(
            "selenium",
            "4.54.0",
            "http://127.0.0.1:24480",
            "http://127.0.0.1:24473",
            List.of("B12"),
            Map.of("java", "25"),
            "chrome",
            2.345));
  }

  @Test
  void fillsEveryCatalogueIdInCatalogueOrderAndMarksTheRestNotRun() {
    var doc =
        results(Map.of("R7-001", new ScenarioResult("R7-001", Status.FAILED, 1200, 0, "chrome")));
    assertThat(doc.scenarios()).hasSize(40);
    assertThat(doc.scenarios().getFirst())
        .isEqualTo(new ScenarioResult("E2E-001", Status.NOT_RUN, 0, 0, "chrome"));
    assertThat(doc.scenarios()).filteredOn(s -> s.status() == Status.FAILED).hasSize(1);
    assertThat(doc.implemented()).isEqualTo(1);
  }

  @Test
  void rejectsAResultWhoseIdIsNotInTheCatalogue() {
    var bad = Map.of("E2E-999", new ScenarioResult("E2E-999", Status.PASSED, 1, 0, "chrome"));
    assertThatThrownBy(() -> results(bad))
        .isInstanceOf(IllegalArgumentException.class)
        .hasMessageContaining("E2E-999");
  }

  @Test
  void serialisesToASchemaValidDocument() {
    JsonNode json =
        results(Map.of("E2E-002", new ScenarioResult("E2E-002", Status.SKIPPED, 3, 0, "chrome")))
            .toJson();
    SCHEMAS.validate("qa-results", json);
    assertThat(json.get("suite").asString()).isEqualTo("l42");
    assertThat(json.get("bugs_active").get(0).asString()).isEqualTo("B12");
    assertThat(json.get("scenarios").get(1).get("status").asString()).isEqualTo("skipped");
    assertThat(json.get("scenarios").get(0).get("status").asString()).isEqualTo("not-run");
    assertThat(json.get("duration_s").asDouble()).isEqualTo(2.345);
  }

  @Test
  void writesTheValidatedFileUnderTheRunDirectory(@TempDir Path dir) throws Exception {
    Path file = results(Map.of()).write(dir.resolve("results/selenium/control"), SCHEMAS);
    assertThat(file).hasFileName("qa-results.json").exists();
    assertThat(Json.MAPPER.readTree(Files.readString(file)).get("scenarios")).hasSize(40);
  }

  @Test
  void statusesUseTheSchemaSpelling() {
    assertThat(Status.NOT_RUN.json()).isEqualTo("not-run");
    assertThat(Status.PASSED.json()).isEqualTo("passed");
  }

  @Test
  void aResultRefusesNegativeDurations() {
    assertThatThrownBy(() -> new ScenarioResult("E2E-001", Status.PASSED, -1, 0, "chrome"))
        .isInstanceOf(IllegalArgumentException.class);
  }
}
