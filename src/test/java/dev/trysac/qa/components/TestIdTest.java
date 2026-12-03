package dev.trysac.qa.components;

import static org.assertj.core.api.Assertions.assertThat;

import dev.trysac.qa.support.Json;
import java.io.InputStream;
import java.lang.reflect.Field;
import java.lang.reflect.Modifier;
import java.util.ArrayList;
import java.util.List;
import org.junit.jupiter.api.Test;
import tools.jackson.databind.JsonNode;

/** TestId is generated: it must hold exactly the contract ids, so a stale copy fails here. */
class TestIdTest {

  @Test
  void holdsExactlyTheContractIds() throws Exception {
    JsonNode contract;
    try (InputStream in = TestIdTest.class.getResourceAsStream("/aforo/testids.json")) {
      contract = Json.MAPPER.readTree(in).get("contract");
    }
    List<String> expected = new ArrayList<>();
    for (String key : contract.propertyNames()) {
      expected.add(contract.get(key).get("id").asString());
    }
    List<String> actual = new ArrayList<>();
    for (Field f : TestId.class.getDeclaredFields()) {
      if (Modifier.isStatic(f.getModifiers()) && f.getType() == String.class) {
        actual.add((String) f.get(null));
      }
    }
    assertThat(actual).containsExactlyInAnyOrderElementsOf(expected);
  }
}
