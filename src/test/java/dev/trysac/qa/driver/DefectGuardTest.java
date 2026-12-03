package dev.trysac.qa.driver;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.List;
import org.junit.jupiter.api.Test;

class DefectGuardTest {

  @Test
  void aControlBuildWithoutTheAttributeMatchesAControlRun() {
    assertThat(DefectGuard.mismatch(null, List.of())).isEmpty();
  }

  @Test
  void theAttributeIsComparedAsASet() {
    assertThat(DefectGuard.mismatch(" b15 ,B11", List.of("B11", "B15"))).isEmpty();
  }

  @Test
  void aBuildWithOtherDefectsIsAMismatch() {
    assertThat(DefectGuard.mismatch("B12", List.of("B11")))
        .contains("SUT web build mismatch: expected [B11] in <html data-qa-bugs>, found [B12]");
  }

  @Test
  void aControlBuildIsAMismatchForADefectRun() {
    assertThat(DefectGuard.mismatch(null, List.of("B11")))
        .contains("SUT web build mismatch: expected [B11] in <html data-qa-bugs>, found []");
  }
}
