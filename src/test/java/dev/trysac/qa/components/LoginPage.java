package dev.trysac.qa.components;

import dev.trysac.qa.api.Seed;
import java.util.regex.Pattern;
import org.openqa.selenium.support.ui.Select;

/** The sign-in screen and the organization switcher (port of L42 {@code login}). */
public final class LoginPage {

  static final Pattern AGENDA = Pattern.compile("/agenda(\\?.*)?$");

  private final Ui ui;

  public LoginPage(Ui ui) {
    this.ui = ui;
  }

  /** Signs in and, for a user with several organizations, selects the first one. */
  public void login(String userKey) {
    Seed.User user = Seed.user(userKey);
    login(userKey, user.orgs().get(0));
  }

  /** Signs in and selects {@code orgSlug} when the user belongs to several organizations. */
  public void login(String userKey, String orgSlug) {
    Seed.User user = Seed.user(userKey);
    ui.open("/login");
    ui.fill(TestId.LOGIN_EMAIL, user.email());
    ui.fill(TestId.LOGIN_PASSWORD, Seed.password());
    ui.click(TestId.LOGIN_SUBMIT);
    ui.urlMatches(AGENDA);
    ui.visible(TestId.AGENDA_LIST);
    if (user.orgs().size() > 1) {
      switchOrg(orgSlug);
    }
  }

  /** Selects an organization and waits for the agenda to reload. */
  public void switchOrg(String orgSlug) {
    new Select(ui.visible(TestId.ORG_SWITCH)).selectByValue(orgSlug);
    ui.attributeIs(TestId.AGENDA_LIST, "aria-busy", "false");
  }
}
