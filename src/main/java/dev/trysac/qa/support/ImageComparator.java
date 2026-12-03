package dev.trysac.qa.support;

import java.awt.image.BufferedImage;
import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Locale;
import java.util.Map;
import javax.imageio.ImageIO;

/**
 * Pixel comparison against PNG baselines. A pixel differs when any channel moves by more than
 * {@value #CHANNEL_TOLERANCE}; a screenshot fails when more than 0.1 % of its pixels differ.
 */
public final class ImageComparator {

  static final int CHANNEL_TOLERANCE = 8;
  static final double MAX_RATIO = 0.001;

  private final Path dir;
  private final boolean update;

  /**
   * @param dir the baseline directory
   * @param update write the baseline instead of comparing ({@code UPDATE_SNAPSHOTS=1})
   */
  public ImageComparator(Path dir, boolean update) {
    this.dir = dir;
    this.update = update;
  }

  /** Whether {@code UPDATE_SNAPSHOTS=1} is set. */
  public static boolean updateRequested(Map<String, String> env) {
    return "1".equals(env.get("UPDATE_SNAPSHOTS"));
  }

  /** The share of pixels that differ; 1.0 when the sizes differ. */
  public static double diffRatio(BufferedImage a, BufferedImage b) {
    if (a.getWidth() != b.getWidth() || a.getHeight() != b.getHeight()) {
      return 1.0;
    }
    long differing = 0;
    for (int y = 0; y < a.getHeight(); y++) {
      for (int x = 0; x < a.getWidth(); x++) {
        if (differs(a.getRGB(x, y), b.getRGB(x, y))) {
          differing++;
        }
      }
    }
    return (double) differing / ((long) a.getWidth() * a.getHeight());
  }

  private static boolean differs(int p, int q) {
    for (int shift = 0; shift <= 16; shift += 8) {
      if (Math.abs(((p >> shift) & 0xFF) - ((q >> shift) & 0xFF)) > CHANNEL_TOLERANCE) {
        return true;
      }
    }
    return false;
  }

  /**
   * Compares the image with {@code <dir>/<name>.png}; on failure writes {@code <name>.actual.png}.
   *
   * @throws AssertionError if there is no baseline or too many pixels differ
   */
  public void assertMatches(String name, BufferedImage actual) {
    Path baseline = dir.resolve(name + ".png");
    try {
      if (update) {
        Files.createDirectories(dir);
        ImageIO.write(actual, "png", baseline.toFile());
        return;
      }
      if (!Files.exists(baseline)) {
        throw new AssertionError(
            "no baseline " + baseline + "; run with UPDATE_SNAPSHOTS=1 to create it");
      }
      double ratio = diffRatio(ImageIO.read(baseline.toFile()), actual);
      if (ratio > MAX_RATIO) {
        Path out = dir.resolve(name + ".actual.png");
        ImageIO.write(actual, "png", out.toFile());
        throw new AssertionError(
            String.format(
                Locale.ROOT,
                "%s differs from its baseline in %.3f %% of pixels (max %.3f %%); actual: %s",
                name,
                ratio * 100,
                MAX_RATIO * 100,
                out));
      }
    } catch (IOException e) {
      throw new UncheckedIOException("cannot read or write " + baseline, e);
    }
  }
}
