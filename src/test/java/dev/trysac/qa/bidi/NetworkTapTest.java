package dev.trysac.qa.bidi;

import static org.assertj.core.api.Assertions.assertThat;

import dev.trysac.qa.bidi.NetworkTap.Request;
import java.util.Map;
import org.junit.jupiter.api.Test;

class NetworkTapTest {

  private static Request req(String method, String url) {
    return new Request("1", method, url, Map.of());
  }

  @Test
  void opaqueUrlsHaveAnEmptyPathAndMatchNothing() {
    var data = req("GET", "data:image/png;base64,AAAA");
    assertThat(data.path()).isEmpty();
    assertThat(NetworkTap.availability().test(data)).isFalse();
  }

  @Test
  void predicatesMatchMethodAndPath() {
    var availability = req("GET", "http://127.0.0.1:24473/api/v1/orgs/o1/events/e1/availability");
    assertThat(NetworkTap.availability().test(availability)).isTrue();
    assertThat(NetworkTap.bookingPost().test(availability)).isFalse();
    assertThat(
            NetworkTap.bookingPost()
                .test(req("post", "http://127.0.0.1:24473/api/v1/orgs/o1/events/e1/bookings")))
        .isTrue();
  }

  @Test
  void headersAreLookedUpCaseInsensitively() {
    var r = new Request("1", "GET", "http://x/", Map.of("idempotency-key", "k"));
    assertThat(r.header("Idempotency-Key")).contains("k");
  }
}
