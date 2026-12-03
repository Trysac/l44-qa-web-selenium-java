package dev.trysac.qa.support;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.Test;

class CatalogCoverageTest {

  private static final List<String> IDS = List.of("E2E-001", "E2E-002", "R7-001");

  @Test
  void passesWhenEveryIdHasExactlyOneMethod() {
    var methods =
        Map.of("E2E-001", List.of("A#a"), "E2E-002", List.of("A#b"), "R7-001", List.of("B#c"));
    assertThat(CatalogCoverage.problems(IDS, methods)).isEmpty();
  }

  @Test
  void reportsMissingDuplicatedAndUnknownIds() {
    var methods =
        Map.of(
            "E2E-001", List.of("A#a", "B#a"),
            "R7-001", List.of("B#c"),
            "E2E-404", List.of("C#x"));
    assertThat(CatalogCoverage.problems(IDS, methods))
        .containsExactly(
            "E2E-001 has 2 @Scenario methods: A#a, B#a",
            "E2E-002 has no @Scenario method",
            "E2E-404 (C#x) is not in the catalogue");
  }

  @Test
  void scansAPackageForScenarioMethods() {
    var found = CatalogCoverage.scan("dev.trysac.qa.support.fixtures");
    assertThat(found)
        .containsEntry(
            "E2E-001", List.of("dev.trysac.qa.support.fixtures.ScenarioFixtures$Sample#passes"))
        .containsKey("E2E-002");
  }
}
