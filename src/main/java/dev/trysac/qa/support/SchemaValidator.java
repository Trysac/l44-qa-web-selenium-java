package dev.trysac.qa.support;

import com.networknt.schema.Error;
import com.networknt.schema.Schema;
import com.networknt.schema.SchemaLocation;
import com.networknt.schema.SchemaRegistry;
import com.networknt.schema.SpecificationVersion;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.NoSuchFileException;
import java.nio.file.Path;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;
import java.util.stream.Collectors;
import tools.jackson.databind.JsonNode;

/**
 * Validates documents against the L42 schemas in {@code qa/schemas} (draft 2020-12). A schema is
 * named without its version suffix: {@code qa-results} loads {@code qa-results.v1.schema.json}.
 */
public final class SchemaValidator {

  private final Path dir;
  private final SchemaRegistry registry =
      SchemaRegistry.withDefaultDialect(SpecificationVersion.DRAFT_2020_12);
  private final Map<String, Schema> cache = new ConcurrentHashMap<>();

  public SchemaValidator(Path dir) {
    this.dir = dir;
  }

  /**
   * Throws a {@link SchemaException} that lists every violation with its instance location.
   *
   * @param name the schema name, such as {@code qa-results}
   * @param doc the document to check
   */
  public void validate(String name, JsonNode doc) {
    List<Error> errors = cache.computeIfAbsent(name, this::load).validate(doc);
    if (!errors.isEmpty()) {
      throw new SchemaException(
          name
              + ": "
              + errors.stream()
                  .map(e -> e.getInstanceLocation() + " " + e.getMessage())
                  .collect(Collectors.joining("; ")));
    }
  }

  /** The names of the schemas compiled so far. */
  public Set<String> loadedSchemas() {
    return Set.copyOf(cache.keySet());
  }

  private Schema load(String name) {
    Path file = dir.resolve(name + ".v1.schema.json");
    try {
      // The L42 schemas carry a relative $id (qa-results.v1); the file URI is its base IRI.
      return registry.getSchema(
          SchemaLocation.of(file.toUri().toString()), Json.MAPPER.readTree(Files.readString(file)));
    } catch (NoSuchFileException e) {
      throw new SchemaException("unknown schema " + name + ": " + file + " not found", e);
    } catch (IOException e) {
      throw new SchemaException("cannot read schema " + name + " from " + file, e);
    }
  }
}
