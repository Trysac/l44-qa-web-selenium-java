package dev.trysac.qa.steps;

import static org.assertj.core.api.Assertions.assertThat;

import dev.trysac.qa.support.Catalog;
import dev.trysac.qa.support.CatalogCoverage;
import java.nio.file.Path;
import org.junit.jupiter.api.Test;

/** verify-catalog (SPEC R1, F003) over the real scenario classes: runs in {@code make ci}. */
class VerifyCatalogTest {

  @Test
  void everyCatalogueIdHasExactlyOneScenarioMethodAndNoneIsUnknown() {
    var ids = Catalog.load(Path.of("qa")).ids();
    assertThat(ids).hasSize(40);
    assertThat(CatalogCoverage.problems(ids, CatalogCoverage.scan("dev.trysac.qa.steps")))
        .isEmpty();
  }
}
