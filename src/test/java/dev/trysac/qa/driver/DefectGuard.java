package dev.trysac.qa.driver;

import dev.trysac.qa.components.Ui;
import dev.trysac.qa.config.QaConfig;
import java.util.List;
import java.util.Optional;
import java.util.TreeSet;
import org.openqa.selenium.By;
import org.openqa.selenium.JavascriptExecutor;
import org.openqa.selenium.WebDriver;

/**
 * SPEC R6: a run must hit the L09 build that carries exactly the expected defects. L09 sets {@code
 * <html data-qa-bugs="B11,B15">} in QA builds and no attribute in a control build.
 */
public final class DefectGuard {

  private DefectGuard() {}

  /**
   * Compares the attribute with the expected defects.
   *
   * @param attr the {@code data-qa-bugs} value, or {@code null} when the attribute is absent
   * @return the mismatch message, or empty when the build matches
   */
  public static Optional<String> mismatch(String attr, List<String> expected) {
    var found = new TreeSet<>(QaConfig.parseBugs(attr == null ? "" : attr));
    var want = new TreeSet<>(expected);
    if (found.equals(want)) {
      return Optional.empty();
    }
    return Optional.of(
        "SUT web build mismatch: expected "
            + bracket(want)
            + " in <html data-qa-bugs>, found "
            + bracket(found));
  }

  /** Opens the web root, waits for the shell and checks the attribute. */
  static Optional<String> check(WebDriver driver, QaConfig config) {
    driver.get(config.web("/").toString());
    // qaBugs.ts sets the attribute when the bundle loads, before React renders the shell.
    Ui.waitFor(driver).until(d -> !d.findElements(By.cssSelector("#root > *")).isEmpty());
    Object attr =
        ((JavascriptExecutor) driver)
            .executeScript("return document.documentElement.dataset.qaBugs ?? null;");
    return mismatch((String) attr, config.bugs());
  }

  private static String bracket(TreeSet<String> ids) {
    return "[" + String.join(",", ids) + "]";
  }
}
