package dev.trysac.qa.tools;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.stream.Stream;

/**
 * Lines of code as L42 counts them: Java lines that are neither blank nor only a comment. Block
 * comments ({@code /* ... *}{@code /}, Javadoc) are skipped; a trailing comment keeps its line.
 */
public final class Loc {

  private Loc() {}

  /** Counts the {@code .java} files under the given directories; missing ones count 0. */
  public static int count(List<Path> roots) {
    int total = 0;
    for (Path root : roots) {
      if (!Files.isDirectory(root)) {
        continue;
      }
      try (Stream<Path> files = Files.walk(root)) {
        for (Path f : files.filter(p -> p.toString().endsWith(".java")).sorted().toList()) {
          total += countLines(Files.readAllLines(f));
        }
      } catch (IOException e) {
        throw new UncheckedIOException("cannot read " + root, e);
      }
    }
    return total;
  }

  static int countLines(List<String> lines) {
    int n = 0;
    boolean inBlock = false;
    for (String raw : lines) {
      String line = raw.strip();
      if (inBlock) {
        int end = line.indexOf("*/");
        if (end < 0) {
          continue;
        }
        inBlock = false;
        line = line.substring(end + 2).strip();
      }
      if (line.startsWith("/*")) {
        int end = line.indexOf("*/", 2);
        if (end < 0) {
          inBlock = true;
          continue;
        }
        line = line.substring(end + 2).strip();
      }
      if (!line.isEmpty() && !line.startsWith("//")) {
        n++;
      }
    }
    return n;
  }
}
