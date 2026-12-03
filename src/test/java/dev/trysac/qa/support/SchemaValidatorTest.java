package dev.trysac.qa.support;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.nio.file.Path;
import org.junit.jupiter.api.Test;
import tools.jackson.databind.node.ObjectNode;

class SchemaValidatorTest {

  private final SchemaValidator validator = new SchemaValidator(Path.of("qa/schemas"));

  private ObjectNode minimalResults() {
    return (ObjectNode)
        Json.MAPPER.readTree(
            """
            {"schema":"qa-results.v1","runner":"selenium","runner_version":"4.54.0","suite":"l42",
             "catalog":"1.0.0","sut":{"api":"a","web":"w"},"env":{},"bugs_active":[],"duration_s":1.5,
             "scenarios":[{"id":"E2E-001","status":"passed","duration_ms":10,"retries":0,"browser":"chrome"}]}
            """);
  }

  @Test
  void acceptsAValidDocument() {
    validator.validate("qa-results", minimalResults());
  }

  @Test
  void namesTheMissingFieldOfAnInvalidDocument() {
    ObjectNode doc = minimalResults();
    doc.remove("runner");
    assertThatThrownBy(() -> validator.validate("qa-results", doc))
        .isInstanceOf(SchemaException.class)
        .hasMessageContaining("runner");
  }

  @Test
  void rejectsAStatusOutsideTheEnum() {
    ObjectNode doc = minimalResults();
    ((ObjectNode) doc.get("scenarios").get(0)).put("status", "flaky");
    assertThatThrownBy(() -> validator.validate("qa-results", doc))
        .isInstanceOf(SchemaException.class)
        .hasMessageContaining("status");
  }

  @Test
  void failsOnAnUnknownSchemaName() {
    assertThatThrownBy(() -> validator.validate("qa-nothing", minimalResults()))
        .isInstanceOf(SchemaException.class)
        .hasMessageContaining("qa-nothing");
  }

  @Test
  void cachesTheCompiledSchema() {
    validator.validate("qa-results", minimalResults());
    validator.validate("qa-results", minimalResults());
    assertThat(validator.loadedSchemas()).containsExactly("qa-results");
  }
}
