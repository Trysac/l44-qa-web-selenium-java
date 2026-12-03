package dev.trysac.qa.api;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.util.Map;
import org.junit.jupiter.api.Test;

class SeedTest {

  @Test
  void readsUsersOrgsAndEvents() {
    Seed.User ava = Seed.user("ava");
    assertThat(ava.email()).contains("@");
    assertThat(ava.orgs()).isNotEmpty();
    assertThat(Seed.org(ava.orgs().get(0)).slug()).isEqualTo(ava.orgs().get(0));
    assertThat(Seed.event("northwindFull").capacity()).isPositive();
    assertThat(Seed.password()).isNotBlank();
  }

  @Test
  void anUnknownKeyIsAnError() {
    assertThatThrownBy(() -> Seed.user("nobody")).isInstanceOf(IllegalArgumentException.class);
  }

  @Test
  void translatesWithParameters() {
    assertThat(I18n.t("en", "app.skipToContent")).isNotBlank();
    assertThatThrownBy(() -> I18n.t("en", "no.such.key"))
        .isInstanceOf(IllegalArgumentException.class);
    assertThat(I18n.t("en", "app.skipToContent", Map.of()))
        .isEqualTo(I18n.t("en", "app.skipToContent"));
  }
}
