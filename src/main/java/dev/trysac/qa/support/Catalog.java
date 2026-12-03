package dev.trysac.qa.support;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.NoSuchFileException;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import tools.jackson.databind.JsonNode;

/**
 * The L42 catalogue ({@code qa/catalog.yaml}, schema-checked) and its seeded defects ({@code
 * qa/bugs.yaml}).
 */
public final class Catalog {

  /** One catalogue scenario. */
  public record Entry(String id, String title, String layer, List<String> tags) {}

  /** One seeded defect. */
  public record Bug(String id, String rule, String layerExpected, String description) {}

  private final String version;
  private final Map<String, Entry> scenarios;
  private final Map<String, Bug> bugs;

  private Catalog(String version, Map<String, Entry> scenarios, Map<String, Bug> bugs) {
    this.version = version;
    this.scenarios = scenarios;
    this.bugs = bugs;
  }

  /**
   * Loads {@code catalog.yaml} and {@code bugs.yaml} from a directory laid out like {@code qa/}.
   *
   * @throws SchemaException if the catalogue breaks qa-catalog.v1
   * @throws IllegalStateException if a file is missing or unreadable
   */
  public static Catalog load(Path qaDir) {
    JsonNode catalog = read(qaDir.resolve("catalog.yaml"));
    try {
      new SchemaValidator(qaDir.resolve("schemas")).validate("qa-catalog", catalog);
    } catch (SchemaException e) {
      throw new SchemaException(qaDir.resolve("catalog.yaml") + ": " + e.getMessage(), e);
    }
    Map<String, Entry> scenarios = new LinkedHashMap<>();
    for (JsonNode s : catalog.get("scenarios")) {
      List<String> tags = new ArrayList<>();
      s.path("tags").forEach(t -> tags.add(t.asString()));
      String id = s.get("id").asString();
      scenarios.put(
          id,
          new Entry(id, s.get("title").asString(), s.get("layer").asString(), List.copyOf(tags)));
    }
    Map<String, Bug> bugs = new LinkedHashMap<>();
    for (JsonNode b : read(qaDir.resolve("bugs.yaml")).path("bugs")) {
      String id = b.get("id").asString();
      bugs.put(
          id,
          new Bug(
              id,
              b.path("rule").asString(),
              b.path("layer_expected").asString(),
              b.path("description").asString()));
    }
    return new Catalog(catalog.get("version").asString(), scenarios, bugs);
  }

  private static JsonNode read(Path file) {
    try {
      return Json.YAML.readTree(Files.readString(file));
    } catch (NoSuchFileException e) {
      throw new IllegalStateException(file + " not found", e);
    } catch (IOException e) {
      throw new IllegalStateException("cannot read " + file, e);
    }
  }

  /** The catalogue version, such as {@code 1.0.0}. */
  public String version() {
    return version;
  }

  /** The scenarios in catalogue order. */
  public List<Entry> scenarios() {
    return List.copyOf(scenarios.values());
  }

  /** The scenario ids in catalogue order. */
  public List<String> ids() {
    return List.copyOf(scenarios.keySet());
  }

  /** Returns the scenario with this id. */
  public Entry scenario(String id) {
    Entry e = scenarios.get(id);
    if (e == null) {
      throw new IllegalArgumentException(id + " is not in catalogue " + version);
    }
    return e;
  }

  /** Whether the id is a catalogue scenario. */
  public boolean has(String id) {
    return scenarios.containsKey(id);
  }

  /** All seeded defects. */
  public List<Bug> bugs() {
    return List.copyOf(bugs.values());
  }

  /** The defects a web suite is expected to catch (B11–B20). */
  public List<String> webBugIds() {
    return bugs.values().stream()
        .filter(b -> b.layerExpected().equals("e2e"))
        .map(Bug::id)
        .toList();
  }

  /** Whether the id is a seeded defect. */
  public boolean isBug(String id) {
    return bugs.containsKey(id);
  }
}
