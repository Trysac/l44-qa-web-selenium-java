package dev.trysac.qa.steps;

import static org.assertj.core.api.Assertions.assertThat;

import dev.trysac.qa.api.I18n;
import dev.trysac.qa.api.Seed;
import dev.trysac.qa.components.LoginPage;
import dev.trysac.qa.components.TestId;
import dev.trysac.qa.components.Ui;
import dev.trysac.qa.driver.Browser;
import dev.trysac.qa.driver.E2e;
import dev.trysac.qa.support.Scenario;
import java.util.Map;
import java.util.regex.Pattern;
import org.junit.jupiter.api.Test;
import org.openqa.selenium.Keys;
import org.openqa.selenium.interactions.Actions;
import org.openqa.selenium.support.ui.Select;

/** Port of the vendor {@code shell.spec.ts}: language, organization, theme, keyboard. */
@E2e
class ShellE2eTest {

  @Test
  @Scenario("E2E-024")
  void switchingToSpanishTranslatesTheUiAndPersists(Browser browser) {
    var ui = browser.ui();
    new LoginPage(ui).login("emma");
    new Select(ui.visible(TestId.LANG_SWITCH)).selectByValue("es");
    htmlIs(ui, "lang", "es");
    ui.textContains(Ui.id(TestId.NAV_AGENDA), I18n.t("es", "nav.agenda"));
    assertThat(ui.visible(TestId.NAV_AGENDA).getText()).isEqualTo(I18n.t("es", "nav.agenda"));
    assertThat(ui.visible(TestId.NAV_MY_BOOKINGS).getText())
        .isEqualTo(I18n.t("es", "nav.myBookings"));
    assertThat(ui.visible(TestId.MAIN_NAV).getAccessibleName())
        .isEqualTo(I18n.t("es", "nav.label"));
    ui.reload();
    htmlIs(ui, "lang", "es");
    ui.textContains(Ui.id(TestId.NAV_MY_BOOKINGS), I18n.t("es", "nav.myBookings"));
    ui.open("/events/00000000-0000-4000-8000-000000000000");
    ui.attributeIs(TestId.PROBLEM_ALERT, "data-problem-code", "not-found");
    ui.textContains(Ui.id(TestId.PROBLEM_ALERT), I18n.t("es", "problem.not-found"));
    new Select(ui.visible(TestId.LANG_SWITCH)).selectByValue("en");
    htmlIs(ui, "lang", "en");
    ui.textContains(Ui.id(TestId.NAV_MY_BOOKINGS), I18n.t("en", "nav.myBookings"));
  }

  @Test
  @Scenario("E2E-025")
  void switchingOrganizationShowsOnlyThatTenantsEvents(Browser browser) {
    var ui = browser.ui();
    var ateneo = Seed.event("ateneoOpen");
    var login = new LoginPage(ui);
    login.login("emma", "northwind");
    ui.fill(TestId.FILTER_TEXT, ateneo.title());
    ui.click(TestId.FILTER_APPLY);
    Steps.idle(ui);
    assertThat(ui.attrs(TestId.EVENT_CARD, "data-event-id")).doesNotContain(ateneo.id());
    login.switchOrg("ateneo-andino");
    ui.fill(TestId.FILTER_TEXT, ateneo.title());
    ui.click(TestId.FILTER_APPLY);
    ui.visible(Ui.id(TestId.EVENT_CARD, "data-event-id", ateneo.id()));
    ui.click(TestId.FILTER_CLEAR);
    Steps.idle(ui);
    assertThat(ui.attrs(TestId.EVENT_CARD, "data-event-id"))
        .doesNotContain(Seed.event("northwindOpen").id());
  }

  @Test
  @Scenario("E2E-026")
  void theThemeToggleSwitchesLightAndDarkAndPersists(Browser browser) {
    var ui = browser.ui();
    Steps.colorScheme(browser.driver(), "light");
    new LoginPage(ui).login("emma");
    var toggle = ui.visible(TestId.THEME_TOGGLE);
    assertThat(toggle.getAccessibleName()).isEqualTo(I18n.t("en", "settings.toggleTheme"));
    toggle.click();
    htmlIs(ui, "data-theme", "dark");
    ui.attributeIs(TestId.THEME_TOGGLE, "aria-pressed", "true");
    String darkBg = bodyBackground(ui);
    ui.reload();
    htmlIs(ui, "data-theme", "dark");
    ui.click(TestId.THEME_TOGGLE);
    htmlIs(ui, "data-theme", "light");
    assertThat(bodyBackground(ui)).isNotEqualTo(darkBg);
  }

  @Test
  @Scenario("E2E-027")
  void theLoginFormAndSkipLinkWorkWithTheKeyboardOnly(Browser browser) {
    var ui = browser.ui();
    var keys = new Actions(browser.driver());
    ui.open("/login");
    ui.visible(TestId.LOGIN_FORM);
    keys.sendKeys(Keys.TAB).perform();
    focused(ui, TestId.SKIP_LINK);
    keys.sendKeys(Keys.ENTER).perform();
    focused(ui, TestId.MAIN);
    ui.js("arguments[0].focus();", ui.visible(TestId.LOGIN_EMAIL));
    keys.sendKeys(Seed.user("emma").email()).sendKeys(Keys.TAB).perform();
    focused(ui, TestId.LOGIN_PASSWORD);
    keys.sendKeys(Seed.password()).sendKeys(Keys.ENTER).perform();
    ui.urlMatches(Pattern.compile("/agenda(\\?.*)?$"));
    var nav = ui.visible(TestId.NAV_MY_BOOKINGS);
    @SuppressWarnings("unchecked")
    var outline =
        (Map<String, Object>)
            ui.js(
                "const el = arguments[0]; el.focus(); const s = getComputedStyle(el);"
                    + "return {style: s.outlineStyle, width: parseFloat(s.outlineWidth),"
                    + " shadow: s.boxShadow};",
                nav);
    boolean ring =
        (!"none".equals(outline.get("style")) && ((Number) outline.get("width")).doubleValue() >= 2)
            || !"none".equals(outline.get("shadow"));
    assertThat(ring).as("visible focus indicator, got %s", outline).isTrue();
  }

  static void htmlIs(Ui ui, String attribute, String value) {
    ui.until("<html " + attribute + "> != " + value, () -> value.equals(Steps.html(ui, attribute)));
  }

  static void focused(Ui ui, String testId) {
    ui.until(
        testId + " is not focused (" + ui.focusedTestId() + ")",
        () -> testId.equals(ui.focusedTestId()));
  }

  private static String bodyBackground(Ui ui) {
    return (String) ui.js("return getComputedStyle(document.body).backgroundColor;");
  }
}
