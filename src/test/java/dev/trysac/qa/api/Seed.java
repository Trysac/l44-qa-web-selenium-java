package dev.trysac.qa.api;

import dev.trysac.qa.support.Json;
import java.io.IOException;
import java.io.InputStream;
import java.io.UncheckedIOException;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import tools.jackson.databind.JsonNode;

/**
 * The frozen seed of the Aforo contract ({@code aforo/fixtures.json}): users, organizations, venues
 * and events, exactly as L42's vendored {@code @aforo/e2e} sees them.
 */
public final class Seed {

  private static final JsonNode ROOT = load();

  private Seed() {}

  private static JsonNode load() {
    try (InputStream in = Seed.class.getResourceAsStream("/aforo/fixtures.json")) {
      if (in == null) {
        throw new IllegalStateException("aforo/fixtures.json is not on the test classpath");
      }
      return Json.MAPPER.readTree(in);
    } catch (IOException e) {
      throw new UncheckedIOException(e);
    }
  }

  /** The API's fixed clock ({@code AFORO_CLOCK_FIXED}). */
  public static Instant clock() {
    return Instant.parse(ROOT.get("clock").asString());
  }

  /** The password every seed user shares. */
  public static String password() {
    return ROOT.get("password").asString();
  }

  /** Number of events a member sees on the agenda. */
  public static int memberVisibleEventCount() {
    return ROOT.get("memberVisibleEventCount").asInt();
  }

  /** A seed user by key, such as {@code ava}. */
  public static User user(String key) {
    JsonNode u = require("users", key);
    List<String> orgs = new ArrayList<>(u.get("roles").propertyNames());
    return new User(
        key,
        u.get("id").asString(),
        u.get("email").asString(),
        u.get("displayName").asString(),
        orgs);
  }

  /** An organization by slug, such as {@code northwind}. */
  public static Org org(String slug) {
    JsonNode o = require("orgs", slug);
    return new Org(o.get("id").asString(), slug, o.get("name").asString());
  }

  /** A venue by key, such as {@code ct-madrid}. */
  public static Venue venue(String key) {
    JsonNode v = require("venues", key);
    return new Venue(
        v.get("id").asString(), v.get("orgId").asString(), v.get("timezone").asString());
  }

  /** An event by key, such as {@code northwindOpen}. */
  public static Event event(String key) {
    JsonNode e = require("events", key);
    return new Event(
        e.get("id").asString(),
        e.get("orgId").asString(),
        e.get("title").asString(),
        e.get("capacity").asInt(),
        e.get("seatsTaken").asInt(),
        e.get("waitlistTaken").asInt(),
        e.get("status").asString());
  }

  private static JsonNode require(String group, String key) {
    JsonNode node = ROOT.path(group).path(key);
    if (node.isMissingNode()) {
      throw new IllegalArgumentException("seed has no " + group + "." + key);
    }
    return node;
  }

  /**
   * @param orgs the slugs of the user's memberships, in seed order
   */
  public record User(String key, String id, String email, String displayName, List<String> orgs) {}

  public record Org(String id, String slug, String name) {}

  public record Venue(String id, String orgId, String timezone) {}

  public record Event(
      String id,
      String orgId,
      String title,
      int capacity,
      int seatsTaken,
      int waitlistTaken,
      String status) {}
}
