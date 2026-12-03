package dev.trysac.qa.support;

import static org.assertj.core.api.Assertions.assertThat;

import java.nio.file.Path;
import org.junit.jupiter.api.Test;

/** SPEC Interface Contracts: the L42 and r1-aforo-spec copies are byte-for-byte. */
class VerifyQaSourceTest {

  @Test
  void theL42CopyMatchesItsPins() {
    assertThat(QaSource.mismatches(Path.of("."), Path.of("qa/SOURCE"))).isEmpty();
  }

  @Test
  void theAforoContractDataMatchesItsPins() {
    Path dir = Path.of("src/test/resources/aforo");
    assertThat(QaSource.mismatches(dir, dir.resolve("SOURCE"))).isEmpty();
  }
}
