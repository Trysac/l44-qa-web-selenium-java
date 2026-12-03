package dev.trysac.qa.tools;

import dev.trysac.qa.support.Catalog;
import dev.trysac.qa.support.Json;
import dev.trysac.qa.support.SchemaException;
import dev.trysac.qa.support.SchemaValidator;
import java.io.IOException;
import java.io.PrintStream;
import java.io.UncheckedIOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.OffsetDateTime;
import java.time.ZoneOffset;
import java.time.format.DateTimeFormatter;
import java.time.temporal.ChronoUnit;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.TreeMap;
import java.util.TreeSet;
import java.util.stream.Stream;
import tools.jackson.core.JacksonException;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.node.ArrayNode;
import tools.jackson.databind.node.ObjectNode;

/**
 * Port of L42 {@code aggregate.py}: scores every {@code qa-results.json} under a results directory
 * into qa-scoreboard.v1 (SPEC R3, R9). A defect is detected by a runner when its run fails a
 * scenario that the runner's control run did not fail. The pinned L42 runners are merged in.
 *
 * <pre>Scoreboard &lt;results-dir&gt; &lt;out-dir&gt;</pre>
 */
public final class Scoreboard {

  static final List<String> EXPECTED = List.of("selenium");
  static final Path PINNED = Path.of("qa/l42/scoreboard.json");

  /** The sources counted as the Selenium arm's LOC (docs/selenium-vs-playwright.md). */
  static final List<Path> LOC_ROOTS =
      Stream.of("steps", "components", "bidi", "driver", "api")
          .map(p -> Path.of("src/test/java/dev/trysac/qa", p))
          .toList();

  private final Catalog catalog;
  private final SchemaValidator schemas;

  public Scoreboard(Catalog catalog, SchemaValidator schemas) {
    this.catalog = catalog;
    this.schemas = schemas;
  }

  private record Doc(Path file, JsonNode json) {}

  private List<Doc> load(Path resultsDir) {
    List<Path> files;
    try (Stream<Path> walk = Files.walk(resultsDir)) {
      files =
          walk.filter(p -> p.getFileName().toString().equals("qa-results.json")).sorted().toList();
    } catch (IOException e) {
      throw new ScoreboardException(resultsDir + ": cannot read the results directory", e);
    }
    if (files.isEmpty()) {
      throw new ScoreboardException(resultsDir + ": no qa-results.json found");
    }
    List<Doc> docs = new ArrayList<>();
    for (Path f : files) {
      JsonNode doc;
      try {
        doc = Json.MAPPER.readTree(Files.readString(f));
      } catch (JacksonException | IOException e) {
        throw new ScoreboardException(f + ": invalid JSON: " + e.getMessage(), e);
      }
      try {
        schemas.validate("qa-results", doc);
      } catch (SchemaException e) {
        throw new ScoreboardException(f + ": schema violation: " + e.getMessage(), e);
      }
      String version = doc.get("catalog").asString();
      if (!version.equals(catalog.version())) {
        throw new ScoreboardException(f + ": catalog " + version + " != " + catalog.version());
      }
      Set<String> unknown = new TreeSet<>();
      doc.get("scenarios").forEach(s -> unknown.add(s.get("id").asString()));
      unknown.removeIf(catalog::has);
      if (!unknown.isEmpty()) {
        throw new ScoreboardException(f + ": unknown scenario ids " + unknown);
      }
      Set<String> badBugs = new TreeSet<>();
      doc.get("bugs_active").forEach(b -> badBugs.add(b.asString()));
      badBugs.removeIf(catalog::isBug);
      if (!badBugs.isEmpty()) {
        throw new ScoreboardException(f + ": unknown defect ids " + badBugs);
      }
      docs.add(new Doc(f, doc));
    }
    return docs;
  }

  private static Set<String> withStatus(JsonNode doc, String status) {
    Set<String> out = new TreeSet<>();
    doc.get("scenarios")
        .forEach(s -> {
          if (s.get("status").asString().equals(status)) {
            out.add(s.get("id").asString());
          }
        });
    return out;
  }

  /**
   * One run per defect build and one control: a second run of the same set would overwrite the
   * first cell (last write wins), and a run with two defects cannot say which one it caught.
   */
  private static void checkOneRunPerDefect(String runner, List<JsonNode> runs) {
    Set<Set<String>> seen = new HashSet<>();
    for (JsonNode r : runs) {
      Set<String> bugs = new TreeSet<>();
      r.get("bugs_active").forEach(b -> bugs.add(b.asString()));
      if (bugs.size() > 1) {
        throw new ScoreboardException(runner + ": a run activates more than one defect " + bugs);
      }
      if (!seen.add(bugs)) {
        throw new ScoreboardException(runner + ": more than one run with bugs_active " + bugs);
      }
    }
  }

  /**
   * Builds the scoreboard.
   *
   * @param resultsDir the directory searched recursively for qa-results.json
   * @param loc the LOC per runner; a runner without an entry gets {@code null}
   * @param pinned an L42 scoreboard whose runners are merged in, or {@code null}
   * @throws ScoreboardException naming the file and the reason
   */
  public JsonNode build(Path resultsDir, Map<String, Integer> loc, JsonNode pinned) {
    Map<String, List<JsonNode>> byRunner = new TreeMap<>();
    for (Doc d : load(resultsDir)) {
      byRunner
          .computeIfAbsent(d.json().get("runner").asString(), k -> new ArrayList<>())
          .add(d.json());
    }
    List<String> web = catalog.webBugIds();
    Map<String, ObjectNode> runners = new TreeMap<>();
    Map<String, Map<String, ObjectNode>> matrix = new LinkedHashMap<>();
    catalog.bugs().forEach(b -> matrix.put(b.id(), new TreeMap<>()));

    for (var entry : byRunner.entrySet()) {
      String runner = entry.getKey();
      List<JsonNode> runs = entry.getValue();
      checkOneRunPerDefect(runner, runs);
      JsonNode control =
          runs.stream().filter(r -> r.get("bugs_active").isEmpty()).findFirst().orElse(null);
      if (control == null && runs.stream().anyMatch(r -> !r.get("bugs_active").isEmpty())) {
        // A fresh failure only means "detected" against what already fails on the clean build.
        throw new ScoreboardException(runner + ": defect runs need a control run to score against");
      }
      Set<String> baseline = control == null ? Set.of() : withStatus(control, "failed");
      Set<String> implemented = new HashSet<>();
      for (JsonNode r : runs) {
        r.get("scenarios")
            .forEach(s -> {
              if (!s.get("status").asString().equals("not-run")) {
                implemented.add(s.get("id").asString());
              }
            });
      }
      matrix.values().forEach(row -> row.put(runner, cell("not-run", Set.of())));
      for (JsonNode r : runs) {
        Set<String> fresh = withStatus(r, "failed");
        fresh.removeAll(baseline);
        for (JsonNode b : r.get("bugs_active")) {
          matrix
              .get(b.asString())
              .put(runner, cell(fresh.isEmpty() ? "missed" : "detected", fresh));
        }
      }
      int detected = 0;
      for (String b : web) {
        if (matrix.get(b).get(runner).get("result").asString().equals("detected")) {
          detected++;
        }
      }
      ObjectNode row = Json.MAPPER.createObjectNode();
      row.put("runner_version", runs.getFirst().get("runner_version").asString());
      ObjectNode coverage = row.putObject("coverage");
      coverage.put("implemented", implemented.size());
      coverage.put("total", catalog.ids().size());
      row.put("detected", detected);
      row.put("detectable", web.size());
      if (control == null) {
        row.putNull("false_positives");
      } else {
        row.put("false_positives", baseline.size());
      }
      row.put(
          "p50_duration_s",
          median(runs.stream().map(r -> r.get("duration_s").asDouble()).toList()));
      Integer lines = loc.get(runner);
      if (lines == null) {
        row.putNull("loc");
      } else {
        row.put("loc", lines);
      }
      row.put("runs", runs.size());
      runners.put(runner, row);
    }

    if (pinned != null) {
      for (var p : pinned.get("runners").properties()) {
        runners.putIfAbsent(p.getKey(), (ObjectNode) p.getValue().deepCopy());
      }
      for (var row : pinned.get("matrix").properties()) {
        for (var c : row.getValue().properties()) {
          matrix
              .computeIfAbsent(row.getKey(), k -> new TreeMap<>())
              .putIfAbsent(c.getKey(), (ObjectNode) c.getValue().deepCopy());
        }
      }
    }

    ObjectNode out = Json.MAPPER.createObjectNode();
    out.put("schema", "qa-scoreboard.v1");
    out.put("catalog", catalog.version());
    out.put(
        "generated_at",
        OffsetDateTime.now(ZoneOffset.UTC)
            .truncatedTo(ChronoUnit.SECONDS)
            .format(DateTimeFormatter.ISO_OFFSET_DATE_TIME)
            .replace("Z", "+00:00"));
    ObjectNode r = out.putObject("runners");
    runners.forEach(r::set);
    ObjectNode m = out.putObject("matrix");
    matrix.forEach((bug, cells) -> {
      ObjectNode row = m.putObject(bug);
      cells.forEach(row::set);
    });
    ArrayNode missing = out.putArray("missing_runners");
    EXPECTED.stream().filter(e -> !runners.containsKey(e)).forEach(missing::add);
    schemas.validate("qa-scoreboard", out);
    return out;
  }

  private static ObjectNode cell(String result, Set<String> scenarios) {
    ObjectNode c = Json.MAPPER.createObjectNode();
    c.put("result", result);
    ArrayNode list = c.putArray("scenarios");
    new TreeSet<>(scenarios).forEach(list::add);
    return c;
  }

  /** The median; the mean of the middle two for an even count. */
  static double median(List<Double> values) {
    List<Double> sorted = values.stream().sorted().toList();
    int n = sorted.size();
    return n % 2 == 1 ? sorted.get(n / 2) : (sorted.get(n / 2 - 1) + sorted.get(n / 2)) / 2;
  }

  /**
   * Renders the scoreboard in the L42 Markdown layout.
   *
   * @param pinnedRunners the runners copied from L42, noted under the table
   */
  static String markdown(JsonNode board, List<String> pinnedRunners) {
    List<String> names = new ArrayList<>();
    board.get("runners").propertyNames().forEach(names::add);
    StringBuilder md = new StringBuilder();
    md.append("# Scoreboard (catalog ").append(board.get("catalog").asString()).append(")\n\n");
    md.append("Generated ").append(board.get("generated_at").asString()).append(".\n\n");
    md.append(
        "| Runner | Version | Coverage | Detected (web) | False positives | p50 s | LOC | Runs |\n");
    md.append("|---|---|---|---|---|---|---|---|\n");
    for (String name : names) {
      JsonNode r = board.get("runners").get(name);
      md.append(
          String.format(
              Locale.ROOT,
              "| %s | %s | %d/%d | %d/%d | %s | %.1f | %s | %d |%n",
              name,
              r.get("runner_version").asString(),
              r.get("coverage").get("implemented").asInt(),
              r.get("coverage").get("total").asInt(),
              r.get("detected").asInt(),
              r.get("detectable").asInt(),
              orNa(r.get("false_positives")),
              r.get("p50_duration_s").asDouble(),
              orNa(r.get("loc")),
              r.get("runs").asInt()));
    }
    if (!pinnedRunners.isEmpty()) {
      md.append("\nPinned from L42 v1.0.0: ")
          .append(String.join(", ", pinnedRunners))
          .append(".\n");
    }
    md.append("\n## Defect × runner\n\n| Defect | ")
        .append(String.join(" | ", names))
        .append(" |\n|---|");
    md.append("---|".repeat(names.size())).append('\n');
    for (var row : board.get("matrix").properties()) {
      md.append("| ").append(row.getKey()).append(" |");
      for (String name : names) {
        JsonNode c = row.getValue().get(name);
        md.append(' ').append(c == null ? "not-run" : label(c)).append(" |");
      }
      md.append('\n');
    }
    return md.toString().replace("\r\n", "\n");
  }

  private static String label(JsonNode cell) {
    String result = cell.get("result").asString();
    if (!result.equals("detected")) {
      return result;
    }
    List<String> ids = new ArrayList<>();
    cell.get("scenarios").forEach(s -> ids.add(s.asString()));
    return "detected (" + String.join(", ", ids) + ")";
  }

  private static String orNa(JsonNode n) {
    return n == null || n.isNull() ? "n/a" : n.asString();
  }

  /** Runs the tool and returns the exit code: 0 on success, 2 on bad input. */
  static int run(String[] args) {
    PrintStream err = System.err;
    if (args.length != 2) {
      err.println("usage: Scoreboard <results-dir> <out-dir>");
      return 2;
    }
    try {
      Catalog catalog = Catalog.load(Path.of("qa"));
      Scoreboard sb = new Scoreboard(catalog, new SchemaValidator(Path.of("qa/schemas")));
      JsonNode pinned = Json.MAPPER.readTree(Files.readString(PINNED));
      List<String> pinnedNames = new ArrayList<>();
      pinned.get("runners").propertyNames().forEach(pinnedNames::add);
      JsonNode board = sb.build(Path.of(args[0]), Map.of("selenium", Loc.count(LOC_ROOTS)), pinned);
      Path out = Files.createDirectories(Path.of(args[1]));
      Files.writeString(
          out.resolve("scoreboard.json"),
          Json.MAPPER.writerWithDefaultPrettyPrinter().writeValueAsString(board) + "\n",
          StandardCharsets.UTF_8);
      Files.writeString(
          out.resolve("scoreboard.md"), markdown(board, pinnedNames), StandardCharsets.UTF_8);
      System.out.println("scoreboard: wrote " + out.resolve("scoreboard.json"));
      return 0;
    } catch (ScoreboardException | SchemaException e) {
      err.println("scoreboard: " + e.getMessage());
      return 2;
    } catch (IOException e) {
      throw new UncheckedIOException(e);
    }
  }

  public static void main(String[] args) {
    System.exit(run(args));
  }
}
