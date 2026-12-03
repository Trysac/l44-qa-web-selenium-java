package dev.trysac.qa.config;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.net.URI;
import java.util.Map;
import org.junit.jupiter.api.Test;

class QaConfigTest {

  @Test
  void defaultsPointAtTheLocalSut() {
    QaConfig c = QaConfig.from(Map.of());
    assertThat(c.webUrl()).isEqualTo(URI.create("http://127.0.0.1:24473"));
    assertThat(c.apiUrl()).isEqualTo(URI.create("http://127.0.0.1:24480"));
    assertThat(c.gridUrl()).isEmpty();
    assertThat(c.toxiproxyUrl()).isEmpty();
    assertThat(c.web()).isEqualTo("react");
    assertThat(c.browser()).isEqualTo("chrome");
    assertThat(c.bugs()).isEmpty();
  }

  @Test
  void readsEveryVariable() {
    QaConfig c =
        QaConfig.from(
            Map.of(
                "SUT_WEB_URL", "http://localhost:5173/",
                "SUT_API_URL", "http://[::1]:8080",
                "GRID_URL", "http://127.0.0.1:4444",
                "WEB", " React ",
                "BROWSER", "Firefox",
                "AFORO_QA_BUGS", " b12, B11 ,b12,",
                "TOXIPROXY_URL", "http://127.0.0.1:8474"));
    assertThat(c.webUrl()).hasToString("http://localhost:5173");
    assertThat(c.gridUrl()).contains(URI.create("http://127.0.0.1:4444"));
    assertThat(c.toxiproxyUrl()).contains(URI.create("http://127.0.0.1:8474"));
    assertThat(c.web()).isEqualTo("react");
    assertThat(c.browser()).isEqualTo("firefox");
    assertThat(c.bugs()).containsExactly("B11", "B12");
    assertThat(c.web("/agenda")).hasToString("http://localhost:5173/agenda");
    assertThat(c.api("/healthz")).hasToString("http://[::1]:8080/healthz");
  }

  @Test
  void blankOptionalUrlsMeanAbsent() {
    QaConfig c = QaConfig.from(Map.of("GRID_URL", "  ", "TOXIPROXY_URL", ""));
    assertThat(c.gridUrl()).isEmpty();
    assertThat(c.toxiproxyUrl()).isEmpty();
  }

  @Test
  void refusesNonLoopbackHosts() {
    assertThatThrownBy(() -> QaConfig.from(Map.of("SUT_WEB_URL", "https://aforo.example.com")))
        .isInstanceOf(IllegalArgumentException.class)
        .hasMessageContaining("SUT_WEB_URL must point at a loopback host");
    assertThatThrownBy(() -> QaConfig.from(Map.of("GRID_URL", "http://10.0.0.5:4444")))
        .hasMessageContaining("GRID_URL");
    assertThatThrownBy(() -> QaConfig.from(Map.of("TOXIPROXY_URL", "http://192.168.1.2:8474")))
        .hasMessageContaining("TOXIPROXY_URL");
  }

  @Test
  void refusesNonHttpSchemes() {
    assertThatThrownBy(() -> QaConfig.from(Map.of("SUT_API_URL", "file:///etc/passwd")))
        .hasMessageContaining("http(s) URL");
    assertThatThrownBy(() -> QaConfig.from(Map.of("SUT_API_URL", "127.0.0.1:24480")))
        .hasMessageContaining("SUT_API_URL");
  }

  @Test
  void refusesUnknownBrowsersAndBadDefectIds() {
    assertThatThrownBy(() -> QaConfig.from(Map.of("BROWSER", "safari")))
        .hasMessageContaining("BROWSER");
    assertThatThrownBy(() -> QaConfig.from(Map.of("AFORO_QA_BUGS", "B11;rm -rf")))
        .hasMessageContaining("AFORO_QA_BUGS");
  }
}
