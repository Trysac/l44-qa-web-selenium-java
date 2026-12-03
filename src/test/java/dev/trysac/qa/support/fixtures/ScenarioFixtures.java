package dev.trysac.qa.support.fixtures;

import static org.assertj.core.api.Assertions.assertThat;

import dev.trysac.qa.support.QaResultsExtension;
import dev.trysac.qa.support.Scenario;
import org.junit.jupiter.api.Assumptions;
import org.junit.jupiter.api.Disabled;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.BeforeEachCallback;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.api.extension.ExtensionContext;

/** Classes run only through the JUnit testkit (Surefire skips nested classes). */
public final class ScenarioFixtures {

  private ScenarioFixtures() {}

  /** One scenario per outcome. */
  @ExtendWith(QaResultsExtension.class)
  public static class Sample {
    @Test
    @Scenario("E2E-001")
    void passes() {
      assertThat("E2E-001").startsWith("E2E");
    }

    @Test
    @Scenario("E2E-002")
    void fails() {
      assertThat(1).as("deliberate failure").isEqualTo(2);
    }

    @Test
    @Scenario("E2E-003")
    void aborts() {
      Assumptions.abort("not supported here");
    }

    @Test
    @Disabled("fixture")
    @Scenario("E2E-004")
    void isDisabled() {}

    @Test
    void hasNoScenario() {}
  }

  /** A run whose defect guard failed: nothing may be written. */
  @ExtendWith({QaResultsExtension.class, Suppressed.Guard.class})
  public static class Suppressed {
    /** Stands in for the E2E defect guard. */
    static final class Guard implements BeforeEachCallback {
      @Override
      public void beforeEach(ExtensionContext context) {
        QaResultsExtension.suppressResults(context, "fixture guard mismatch");
      }
    }

    @Test
    @Scenario("R7-001")
    void guardFails() {}
  }

  /** A second class, to check that results accumulate across classes. */
  @ExtendWith(QaResultsExtension.class)
  public static class Second {
    @Test
    @Scenario("R7-012")
    void passes() {}
  }

  /** A method that carries an id outside the catalogue. */
  @ExtendWith(QaResultsExtension.class)
  public static class Unknown {
    @Test
    @Scenario("E2E-999")
    void unknown() {}
  }
}
