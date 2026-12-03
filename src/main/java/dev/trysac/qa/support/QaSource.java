package dev.trysac.qa.support;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.ArrayList;
import java.util.HexFormat;
import java.util.List;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/** Checks the sha256 pins of a {@code SOURCE} file ({@code <sha256> <path>} per line). */
public final class QaSource {

  private static final Pattern LINE = Pattern.compile("([0-9a-f]{64})  (\\S.*)");

  private QaSource() {}

  /**
   * Lists every pinned file that is missing or whose content changed, and every malformed line.
   *
   * @param baseDir the directory the pinned paths are relative to
   * @param sourceFile the SOURCE file
   */
  public static List<String> mismatches(Path baseDir, Path sourceFile) {
    List<String> out = new ArrayList<>();
    try {
      List<String> lines = Files.readAllLines(sourceFile);
      for (int i = 0; i < lines.size(); i++) {
        String line = lines.get(i).strip();
        if (line.isEmpty() || line.startsWith("#")) {
          continue;
        }
        Matcher m = LINE.matcher(line);
        if (!m.matches()) {
          out.add("line " + (i + 1) + ": expected '<sha256>  <path>'");
          continue;
        }
        Path file = baseDir.resolve(m.group(2));
        if (!Files.isRegularFile(file)) {
          out.add(m.group(2) + ": missing");
        } else if (!sha256(file).equals(m.group(1))) {
          out.add(m.group(2) + ": sha256 differs from SOURCE");
        }
      }
    } catch (IOException e) {
      throw new UncheckedIOException("cannot read " + sourceFile, e);
    }
    return out;
  }

  static String sha256(Path file) throws IOException {
    try {
      return HexFormat.of()
          .formatHex(MessageDigest.getInstance("SHA-256").digest(Files.readAllBytes(file)));
    } catch (NoSuchAlgorithmException e) {
      throw new IllegalStateException("SHA-256 is not available", e);
    }
  }
}
