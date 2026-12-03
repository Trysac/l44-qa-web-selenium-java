package dev.trysac.qa.api;

import dev.trysac.qa.config.QaConfig;
import dev.trysac.qa.support.Json;
import java.io.IOException;
import java.io.UncheckedIOException;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.time.Duration;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.UUID;
import tools.jackson.databind.JsonNode;

/** Thin client of the L01 API, used only to arrange state the UI cannot reach quickly. */
public final class AforoApi {

  private static final Duration TIMEOUT = Duration.ofSeconds(15);
  private final QaConfig config;
  private final HttpClient http =
      HttpClient.newBuilder().connectTimeout(Duration.ofSeconds(5)).build();

  public AforoApi(QaConfig config) {
    this.config = config;
  }

  /** A response with its status, headers and parsed JSON body (missing node when empty). */
  public record Response(int status, Map<String, String> headers, String text) {
    public JsonNode json() {
      return text.isBlank() ? Json.MAPPER.missingNode() : Json.MAPPER.readTree(text);
    }

    /** Fails with the body when the status differs. */
    public Response expect(int expected, String what) {
      if (status != expected) {
        throw new AssertionError(what + ": expected " + expected + ", got " + status + " " + text);
      }
      return this;
    }
  }

  /** {@code POST /__test__/reset}: back to the frozen seed (needs AFORO_TEST_MODE=true). */
  public void reset() {
    send("POST", config.api("/__test__/reset"), null, Map.of())
        .expect(204, "POST /__test__/reset (is AFORO_TEST_MODE=true?)");
  }

  /** Signs a seed user in and returns the access token. */
  public String token(String user) {
    Map<String, String> body =
        Map.of("email", Seed.user(user).email(), "password", Seed.password());
    return send("POST", config.api("/api/v1/auth/login"), body, Map.of())
        .expect(200, "POST /api/v1/auth/login as " + user)
        .json()
        .get("accessToken")
        .asString();
  }

  /** Calls {@code /api/v1{path}} as a seed user. */
  public Response call(
      String user, String method, String path, Object body, Map<String, String> headers) {
    Map<String, String> all = new LinkedHashMap<>(headers);
    all.put("Authorization", "Bearer " + token(user));
    return send(method, config.api("/api/v1" + path), body, all);
  }

  public Response call(String user, String method, String path) {
    return call(user, method, path, null, Map.of());
  }

  /** Books seats with a fresh idempotency key; expects 201. */
  public JsonNode book(String user, String orgId, String eventId, int seats) {
    return call(
            user,
            "POST",
            "/orgs/" + orgId + "/events/" + eventId + "/bookings",
            Map.of("seats", seats),
            Map.of("Idempotency-Key", UUID.randomUUID().toString()))
        .expect(201, "book " + eventId + " as " + user)
        .json();
  }

  /** Creates and publishes an event {@code minutesFromClock} after the fixed clock. */
  public JsonNode publishedEvent(
      String owner, String venueKey, String title, long minutesFromClock, int capacity) {
    Seed.Venue venue = Seed.venue(venueKey);
    Instant start = Seed.clock().plus(minutesFromClock, ChronoUnit.MINUTES);
    Map<String, Object> body = new LinkedHashMap<>();
    body.put("venueId", venue.id());
    body.put("title", title);
    body.put("start", start.truncatedTo(ChronoUnit.SECONDS).toString());
    body.put("end", start.plus(90, ChronoUnit.MINUTES).truncatedTo(ChronoUnit.SECONDS).toString());
    body.put("capacity", capacity);
    String events = "/orgs/" + venue.orgId() + "/events";
    String id =
        call(owner, "POST", events, body, Map.of())
            .expect(201, "create event " + title)
            .json()
            .get("id")
            .asString();
    return call(owner, "POST", events + "/" + id + "/publish")
        .expect(200, "publish event " + title)
        .json();
  }

  private Response send(String method, URI uri, Object body, Map<String, String> headers) {
    HttpRequest.Builder req = HttpRequest.newBuilder(uri).timeout(TIMEOUT);
    headers.forEach(req::header);
    if (body == null) {
      req.method(method, HttpRequest.BodyPublishers.noBody());
    } else {
      req.header("Content-Type", "application/json");
      req.method(method, HttpRequest.BodyPublishers.ofString(Json.MAPPER.writeValueAsString(body)));
    }
    try {
      HttpResponse<String> res = http.send(req.build(), HttpResponse.BodyHandlers.ofString());
      Map<String, String> h = new LinkedHashMap<>();
      res.headers().map().forEach((k, v) -> h.put(k.toLowerCase(java.util.Locale.ROOT), v.get(0)));
      return new Response(res.statusCode(), Map.copyOf(h), res.body());
    } catch (IOException e) {
      throw new UncheckedIOException(method + " " + uri, e);
    } catch (InterruptedException e) {
      Thread.currentThread().interrupt();
      throw new IllegalStateException("interrupted: " + method + " " + uri, e);
    }
  }
}
