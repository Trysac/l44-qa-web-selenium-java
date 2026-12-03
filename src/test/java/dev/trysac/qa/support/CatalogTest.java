package dev.trysac.qa.support;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class CatalogTest {

  @Test
  void loadsTheFortyScenariosOfCatalogueOneZeroZero() {
    Catalog catalog = Catalog.load(Path.of("qa"));
    assertThat(catalog.version()).isEqualTo("1.0.0");
    assertThat(catalog.scenarios()).hasSize(40);
    assertThat(catalog.ids()).startsWith("E2E-001").endsWith("R7-012").doesNotHaveDuplicates();
    assertThat(catalog.scenario("R7-001").title()).isNotBlank();
  }

  @Test
  void loadsTheTwentyDefectsAndTheTenWebOnes() {
    Catalog catalog = Catalog.load(Path.of("qa"));
    assertThat(catalog.bugs()).hasSize(20);
    assertThat(catalog.webBugIds())
        .containsExactly("B11", "B12", "B13", "B14", "B15", "B16", "B17", "B18", "B19", "B20");
    assertThat(catalog.isBug("B05")).isTrue();
    assertThat(catalog.isBug("B99")).isFalse();
  }

  @Test
  void rejectsAnUnknownScenarioId() {
    Catalog catalog = Catalog.load(Path.of("qa"));
    assertThatThrownBy(() -> catalog.scenario("E2E-999"))
        .isInstanceOf(IllegalArgumentException.class)
        .hasMessageContaining("E2E-999");
  }

  @Test
  void validatesTheCatalogueAgainstItsSchema(@TempDir Path dir) throws IOException {
    copySchemas(dir);
    Files.writeString(
        dir.resolve("catalog.yaml"), "schema: qa-catalog.v1\nversion: one\nscenarios: []\n");
    Files.copy(Path.of("qa/bugs.yaml"), dir.resolve("bugs.yaml"));
    assertThatThrownBy(() -> Catalog.load(dir))
        .isInstanceOf(SchemaException.class)
        .hasMessageContaining("catalog.yaml");
  }

  @Test
  void reportsAMissingFile(@TempDir Path dir) throws IOException {
    copySchemas(dir);
    assertThatThrownBy(() -> Catalog.load(dir))
        .isInstanceOf(IllegalStateException.class)
        .hasMessageContaining("catalog.yaml");
  }

  private static void copySchemas(Path dir) throws IOException {
    Path schemas = Files.createDirectories(dir.resolve("schemas"));
    try (var files = Files.list(Path.of("qa/schemas"))) {
      for (Path f : files.toList()) {
        Files.copy(f, schemas.resolve(f.getFileName()));
      }
    }
  }
}
