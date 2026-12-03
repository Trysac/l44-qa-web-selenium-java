package dev.trysac.qa.support;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.awt.image.BufferedImage;
import java.nio.file.Path;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class ImageComparatorTest {

  private static BufferedImage image(int w, int h, int rgb) {
    BufferedImage img = new BufferedImage(w, h, BufferedImage.TYPE_INT_RGB);
    for (int y = 0; y < h; y++) {
      for (int x = 0; x < w; x++) {
        img.setRGB(x, y, rgb);
      }
    }
    return img;
  }

  private static BufferedImage withChangedPixels(BufferedImage src, int count) {
    BufferedImage copy = image(src.getWidth(), src.getHeight(), 0);
    copy.getGraphics().drawImage(src, 0, 0, null);
    for (int i = 0; i < count; i++) {
      copy.setRGB(i % src.getWidth(), i / src.getWidth(), 0xFF0000);
    }
    return copy;
  }

  @Test
  void identicalImagesHaveNoDifference() {
    var a = image(100, 100, 0xFFFFFF);
    assertThat(ImageComparator.diffRatio(a, image(100, 100, 0xFFFFFF))).isZero();
  }

  @Test
  void countsTheShareOfPixelsThatDiffer() {
    var a = image(100, 100, 0xFFFFFF);
    assertThat(ImageComparator.diffRatio(a, withChangedPixels(a, 25))).isEqualTo(0.0025);
  }

  @Test
  void ignoresAntiAliasingNoiseBelowTheChannelThreshold() {
    var a = image(10, 10, 0x808080);
    assertThat(ImageComparator.diffRatio(a, image(10, 10, 0x828282))).isZero();
  }

  @Test
  void imagesOfDifferentSizeNeverMatch() {
    assertThat(ImageComparator.diffRatio(image(10, 10, 0), image(10, 11, 0))).isEqualTo(1.0);
  }

  @Test
  void createsTheBaselineWhenUpdating(@TempDir Path dir) {
    var cmp = new ImageComparator(dir, true);
    cmp.assertMatches("home-1280", image(20, 20, 0x00FF00));
    assertThat(dir.resolve("home-1280.png")).exists();
  }

  @Test
  void failsWithoutABaselineWhenNotUpdating(@TempDir Path dir) {
    var cmp = new ImageComparator(dir, false);
    assertThatThrownBy(() -> cmp.assertMatches("home-1280", image(20, 20, 0)))
        .isInstanceOf(AssertionError.class)
        .hasMessageContaining("UPDATE_SNAPSHOTS=1");
  }

  @Test
  void passesUnderTheThresholdAndFailsOverItWritingTheActualImage(@TempDir Path dir) {
    var base = image(100, 100, 0xFFFFFF);
    new ImageComparator(dir, true).assertMatches("page", base);
    var cmp = new ImageComparator(dir, false);
    cmp.assertMatches("page", withChangedPixels(base, 10));
    assertThatThrownBy(() -> cmp.assertMatches("page", withChangedPixels(base, 11)))
        .isInstanceOf(AssertionError.class)
        .hasMessageContaining("0.110 %");
    assertThat(dir.resolve("page.actual.png")).exists();
  }

  @Test
  void readsTheUpdateSwitchFromTheEnvironment() {
    assertThat(ImageComparator.updateRequested(java.util.Map.of("UPDATE_SNAPSHOTS", "1"))).isTrue();
    assertThat(ImageComparator.updateRequested(java.util.Map.of())).isFalse();
  }
}
