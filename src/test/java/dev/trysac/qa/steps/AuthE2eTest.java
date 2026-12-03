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
import java.util.regex.Pattern;
import org.junit.jupiter.api.Test;

/** Port of the vendor {@code auth.spec.ts}: sign-in, wrong password, registration. */
@E2e
class AuthE2eTest {

  @Test
  @Scenario("E2E-001")
  void aSeedMemberSignsInAndLandsOnTheAgenda(Browser browser) {
    var ui = browser.ui();
    new LoginPage(ui).login("emma");
    ui.attributeIs(TestId.USER_MENU, "data-user-id", Seed.user("emma").id());
    ui.attributeIs(TestId.NAV_AGENDA, "aria-current", "page");
  }

  @Test
  @Scenario("E2E-002")
  void aWrongPasswordShowsTheInvalidCredentialsProblem(Browser browser) {
    var ui = browser.ui();
    ui.open("/login");
    ui.fill(TestId.LOGIN_EMAIL, Seed.user("emma").email());
    ui.fill(TestId.LOGIN_PASSWORD, "not-the-password");
    ui.click(TestId.LOGIN_SUBMIT);
    ui.attributeIs(TestId.PROBLEM_ALERT, "data-problem-code", "invalid-credentials");
    var alert = ui.visible(TestId.PROBLEM_ALERT);
    assertThat(alert.getAriaRole()).isEqualTo("alert");
    assertThat(alert.getText()).contains(I18n.t("en", "problem.invalid-credentials"));
    ui.urlMatches(Pattern.compile("/login$"));
  }

  @Test
  @Scenario("E2E-003")
  void aNewVisitorRegistersAndIsSignedIn(Browser browser) {
    var ui = browser.ui();
    ui.open("/login");
    ui.click(TestId.TO_REGISTER);
    ui.urlMatches(Pattern.compile("/register$"));
    ui.fill(TestId.REGISTER_NAME, "Grace Hopper");
    ui.fill(TestId.REGISTER_EMAIL, "grace.e2e@aforo.example");
    ui.fill(TestId.REGISTER_PASSWORD, Seed.password());
    ui.click(TestId.REGISTER_SUBMIT);
    ui.urlMatches(Pattern.compile("/agenda(\\?.*)?$"));
    ui.visible(TestId.USER_MENU);
  }

  @Test
  @Scenario("E2E-004")
  void registeringATakenEmailShowsTheEmailTakenProblem(Browser browser) {
    var ui = browser.ui();
    ui.open("/register");
    ui.fill(TestId.REGISTER_NAME, "Emma Again");
    ui.fill(TestId.REGISTER_EMAIL, Seed.user("emma").email());
    ui.fill(TestId.REGISTER_PASSWORD, Seed.password());
    ui.click(TestId.REGISTER_SUBMIT);
    ui.attributeIs(TestId.PROBLEM_ALERT, "data-problem-code", "email-taken");
    ui.textContains(Ui.id(TestId.PROBLEM_ALERT), I18n.t("en", "problem.email-taken"));
  }
}
