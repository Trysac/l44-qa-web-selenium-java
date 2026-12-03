package dev.trysac.qa.tools;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import dev.trysac.qa.support.Catalog;
import dev.trysac.qa.support.Json;
import dev.trysac.qa.support.QaResults;
import dev.trysac.qa.support.ScenarioResult;
import dev.trysac.qa.support.ScenarioResult.Status;
import dev.trysac.qa.support.SchemaValidator;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import tools.jackson.databind.JsonNode;

class ScoreboardTest {

  private static final Catalog CATALOG = Catalog.load(Path.of("qa"));
  private static final SchemaValidator SCHEMAS = new SchemaValidator(Path.of("qa/schemas"));

  private static void run(
      Path results, String name, List<String> bugs, double seconds, String... failed) {
    Map<String, ScenarioResult> recorded = new HashMap<>();
    for (String id : CATALOG.ids()) {
      recorded.put(id, new ScenarioResult(id, Status.PASSED, 100, 0, "chrome"));
    }
    for (String id : failed) {
      recorded.put(id, new ScenarioResult(id, Status.FAILED, 100, 0, "chrome"));
    }
    QaResults.of(
            CATALOG,
            recorded,
            new QaResults.Run(
                "selenium", "4.54.0", "api", "web", bugs, Map.of(), "chrome", seconds))
        .write(results.resolve("selenium").resolve(name), SCHEMAS);
  }

  private static Scoreboard board() {
    return new Scoreboard(CATALOG, SCHEMAS);
  }

  @Test
  void scoresDetectionAgainstTheControlBaseline(@TempDir Path dir) {
    run(dir, "control", List.of(), 60, "E2E-005");
    run(dir, "B11", List.of("B11"), 70, "E2E-005", "R7-001");
    run(dir, "B17", List.of("B17"), 80, "E2E-005");

    JsonNode out = board().build(dir, Map.of("selenium", 900), null);
    JsonNode sel = out.get("runners").get("selenium");
    assertThat(sel.get("detected").asInt()).isEqualTo(1);
    assertThat(sel.get("detectable").asInt()).isEqualTo(10);
    assertThat(sel.get("false_positives").asInt()).isEqualTo(1);
    assertThat(sel.get("p50_duration_s").asDouble()).isEqualTo(70.0);
    assertThat(sel.get("coverage").get("implemented").asInt()).isEqualTo(40);
    assertThat(sel.get("loc").asInt()).isEqualTo(900);
    assertThat(sel.get("runs").asInt()).isEqualTo(3);
    JsonNode b11 = out.get("matrix").get("B11").get("selenium");
    assertThat(b11.get("result").asString()).isEqualTo("detected");
    assertThat(b11.get("scenarios").get(0).asString()).isEqualTo("R7-001");
    assertThat(out.get("matrix").get("B17").get("selenium").get("result").asString())
        .isEqualTo("missed");
    assertThat(out.get("matrix").get("B01").get("selenium").get("result").asString())
        .isEqualTo("not-run");
    assertThat(out.get("missing_runners")).isEmpty();
    SCHEMAS.validate("qa-scoreboard", out);
  }

  @Test
  void medianOfAnEvenNumberOfRunsIsTheMeanOfTheMiddleTwo() {
    assertThat(Scoreboard.median(List.of(4.0, 1.0, 3.0, 2.0))).isEqualTo(2.5);
  }

  @Test
  void defectRunsWithoutAControlRunAreNotScored(@TempDir Path dir) {
    run(dir, "B11", List.of("B11"), 10, "R7-001");
    assertThatThrownBy(() -> board().build(dir, Map.of(), null))
        .isInstanceOf(ScoreboardException.class)
        .hasMessageContaining("selenium: defect runs need a control run");
  }

  @Test
  void aSecondRunOfTheSameDefectSetIsRejected(@TempDir Path dir) {
    run(dir, "control", List.of(), 10);
    run(dir, "B11", List.of("B11"), 10, "R7-001");
    run(dir, "B11-again", List.of("B11"), 10);
    assertThatThrownBy(() -> board().build(dir, Map.of(), null))
        .isInstanceOf(ScoreboardException.class)
        .hasMessageContaining("selenium: more than one run with bugs_active [B11]");
  }

  @Test
  void aSecondControlRunIsRejected(@TempDir Path dir) {
    run(dir, "control", List.of(), 10);
    run(dir, "control-2", List.of(), 10, "E2E-005");
    assertThatThrownBy(() -> board().build(dir, Map.of(), null))
        .isInstanceOf(ScoreboardException.class)
        .hasMessageContaining("selenium: more than one run with bugs_active []");
  }

  @Test
  void aRunWithTwoActiveDefectsIsRejected(@TempDir Path dir) {
    run(dir, "control", List.of(), 10);
    run(dir, "B11-B12", List.of("B11", "B12"), 10, "R7-001");
    assertThatThrownBy(() -> board().build(dir, Map.of(), null))
        .isInstanceOf(ScoreboardException.class)
        .hasMessageContaining("selenium: a run activates more than one defect [B11, B12]");
  }

  @Test
  void aRunnerWithOnlyAControlLeavesLocUnknown(@TempDir Path dir) {
    run(dir, "control", List.of(), 10);
    JsonNode sel = board().build(dir, Map.of(), null).get("runners").get("selenium");
    assertThat(sel.get("false_positives").asInt()).isZero();
    assertThat(sel.get("loc").isNull()).isTrue();
  }

  @Test
  void mergesThePinnedL42RunnersNextToSelenium(@TempDir Path dir) throws Exception {
    run(dir, "control", List.of(), 60);
    JsonNode pinned = Json.MAPPER.readTree(Files.readString(Path.of("qa/l42/scoreboard.json")));
    JsonNode out = board().build(dir, Map.of(), pinned);
    assertThat(out.get("runners").propertyNames())
        .containsExactly("cypress", "playwright", "selenium");
    assertThat(out.get("runners").get("playwright").get("loc").asInt()).isEqualTo(855);
    assertThat(out.get("matrix").get("B16").get("cypress").get("result").asString())
        .isEqualTo("detected");
    SCHEMAS.validate("qa-scoreboard", out);
    String md = Scoreboard.markdown(out, List.of("cypress", "playwright"));
    assertThat(md)
        .contains("| selenium | 4.54.0 | 40/40 | 0/10 | 0 | 60.0 | n/a | 1 |")
        .contains("| playwright | 1.65.1 | 40/40 | 9/10 | 0 | 73.9 | 855 | 11 |")
        .contains("Pinned from L42 v1.0.0: cypress, playwright.")
        .contains("| B11 | detected (R7-001) | detected (R7-001) | not-run |");
  }

  @Test
  void anUnknownScenarioIdIsRejectedNamingTheFile(@TempDir Path dir) throws Exception {
    run(dir, "control", List.of(), 1);
    Path file = dir.resolve("selenium/control/qa-results.json");
    Files.writeString(file, Files.readString(file).replace("\"E2E-001\"", "\"E2E-999\""));
    assertThatThrownBy(() -> board().build(dir, Map.of(), null))
        .isInstanceOf(ScoreboardException.class)
        .hasMessageContaining("qa-results.json")
        .hasMessageContaining("unknown scenario ids [E2E-999]");
  }

  @Test
  void anotherCatalogueVersionIsRejected(@TempDir Path dir) throws Exception {
    run(dir, "control", List.of(), 1);
    Path file = dir.resolve("selenium/control/qa-results.json");
    Files.writeString(file, Files.readString(file).replace("\"1.0.0\"", "\"2.0.0\""));
    assertThatThrownBy(() -> board().build(dir, Map.of(), null))
        .isInstanceOf(ScoreboardException.class)
        .hasMessageContaining("catalog 2.0.0 != 1.0.0");
  }

  @Test
  void anUnknownDefectIdIsRejected(@TempDir Path dir) throws Exception {
    run(dir, "B11", List.of("B11"), 1);
    Path file = dir.resolve("selenium/B11/qa-results.json");
    Files.writeString(file, Files.readString(file).replace("\"B11\"", "\"B42\""));
    assertThatThrownBy(() -> board().build(dir, Map.of(), null))
        .isInstanceOf(ScoreboardException.class)
        .hasMessageContaining("unknown defect ids [B42]");
  }

  @Test
  void badJsonAndSchemaViolationsAreRejected(@TempDir Path dir) throws Exception {
    Path file = Files.createDirectories(dir.resolve("x")).resolve("qa-results.json");
    Files.writeString(file, "{not json");
    assertThatThrownBy(() -> board().build(dir, Map.of(), null))
        .isInstanceOf(ScoreboardException.class)
        .hasMessageContaining("invalid JSON");
    Files.writeString(file, "{\"schema\":\"qa-results.v1\"}");
    assertThatThrownBy(() -> board().build(dir, Map.of(), null))
        .isInstanceOf(ScoreboardException.class)
        .hasMessageContaining("schema violation");
  }

  @Test
  void anEmptyResultsDirectoryIsAnError(@TempDir Path dir) {
    assertThatThrownBy(() -> board().build(dir, Map.of(), null))
        .isInstanceOf(ScoreboardException.class)
        .hasMessageContaining("no qa-results.json");
  }

  @Test
  void mainExitsTwoOnABadInputAndZeroOnSuccess(@TempDir Path dir) {
    assertThat(Scoreboard.run(new String[] {dir.toString(), dir.resolve("out").toString()}))
        .isEqualTo(2);
    run(dir, "control", List.of(), 5);
    Path out = dir.resolve("out");
    assertThat(Scoreboard.run(new String[] {dir.toString(), out.toString()})).isZero();
    assertThat(out.resolve("scoreboard.json")).exists();
    assertThat(out.resolve("scoreboard.md")).content().contains("| selenium |");
  }

  @Test
  void mainRejectsAWrongArgumentCount() {
    assertThat(Scoreboard.run(new String[] {"only-one"})).isEqualTo(2);
  }

  @Test
  void countsLinesThatAreNeitherBlankNorOnlyComments(@TempDir Path dir) throws Exception {
    Files.writeString(
        dir.resolve("A.java"),
        "// header\npackage a;\n\n/**\n * doc\n */\nclass A {\n  /* one-line */\n  int x; // trailing\n}\n");
    Files.writeString(dir.resolve("notes.txt"), "ignored\n");
    assertThat(Loc.count(List.of(dir))).isEqualTo(4);
  }
}
