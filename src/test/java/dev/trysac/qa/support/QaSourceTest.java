package dev.trysac.qa.support;

import static org.assertj.core.api.Assertions.assertThat;

import java.nio.file.Files;
import java.nio.file.Path;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class QaSourceTest {

  @Test
  void reportsNothingWhenEveryPinnedFileMatches(@TempDir Path dir) throws Exception {
    Files.writeString(dir.resolve("a.txt"), "hello\n");
    Files.writeString(
        dir.resolve("SOURCE"),
        "# comment\n5891b5b522d5df086d0ff0b110fbd9d21bb4fc7163af34d08286a2e846f6be03  a.txt\n");
    assertThat(QaSource.mismatches(dir, dir.resolve("SOURCE"))).isEmpty();
  }

  @Test
  void reportsChangedAndMissingFiles(@TempDir Path dir) throws Exception {
    Files.writeString(dir.resolve("a.txt"), "changed\n");
    Files.writeString(
        dir.resolve("SOURCE"),
        "5891b5b522d5df086d0ff0b110fbd9d21bb4fc7163af34d08286a2e846f6be03  a.txt\n"
            + "0000000000000000000000000000000000000000000000000000000000000000  gone.txt\n");
    assertThat(QaSource.mismatches(dir, dir.resolve("SOURCE")))
        .containsExactly("a.txt: sha256 differs from SOURCE", "gone.txt: missing");
  }

  @Test
  void rejectsAMalformedLine(@TempDir Path dir) throws Exception {
    Files.writeString(dir.resolve("SOURCE"), "not a pin\n");
    assertThat(QaSource.mismatches(dir, dir.resolve("SOURCE")))
        .containsExactly("line 1: expected '<sha256>  <path>'");
  }
}
