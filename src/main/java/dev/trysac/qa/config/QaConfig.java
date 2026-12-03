package dev.trysac.qa.config;

import java.net.URI;
import java.util.Arrays;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.regex.Pattern;

/**
 * Run configuration read from environment variables, without libraries (card §3).
 *
 * <p>Every URL must point at a loopback host (SPEC R4): the suite resets and seeds the SUT through
 * test-mode endpoints and must never reach a shared environment.
 *
 * @param webUrl the L09 web app ({@code SUT_WEB_URL})
 * @param apiUrl the L01 API ({@code SUT_API_URL})
 * @param gridUrl a Selenium Grid hub ({@code GRID_URL}); empty means a local driver
 * @param web the twin front end under test ({@code WEB}), {@code react} in v1
 * @param browser {@code chrome}, {@code edge} or {@code firefox} ({@code BROWSER})
 * @param bugs the seeded defects the web build is expected to carry ({@code AFORO_QA_BUGS})
 * @param toxiproxyUrl a Toxiproxy admin URL ({@code TOXIPROXY_URL}); unused in v1 (ADR-0004)
 */
public record QaConfig(
    URI webUrl,
    URI apiUrl,
    Optional<URI> gridUrl,
    String web,
    String browser,
    List<String> bugs,
    Optional<URI> toxiproxyUrl) {

  public static final String DEFAULT_WEB = "http://127.0.0.1:24473";
  public static final String DEFAULT_API = "http://127.0.0.1:24480";
  private static final Set<String> BROWSERS = Set.of("chrome", "edge", "firefox");
  private static final Set<String> LOOPBACK = Set.of("127.0.0.1", "localhost", "[::1]", "::1");
  private static final Pattern BUG = Pattern.compile("B\\d{2}");

  public QaConfig {
    requireLoopback("SUT_WEB_URL", webUrl);
    requireLoopback("SUT_API_URL", apiUrl);
    gridUrl.ifPresent(u -> requireLoopback("GRID_URL", u));
    toxiproxyUrl.ifPresent(u -> requireLoopback("TOXIPROXY_URL", u));
    if (!BROWSERS.contains(browser)) {
      throw new IllegalArgumentException("BROWSER must be one of " + BROWSERS + ", got " + browser);
    }
    for (String b : bugs) {
      if (!BUG.matcher(b).matches()) {
        throw new IllegalArgumentException("AFORO_QA_BUGS: " + b + " is not a defect id (Bnn)");
      }
    }
    bugs = List.copyOf(bugs);
  }

  /** Reads the process environment. */
  public static QaConfig fromEnvironment() {
    return from(System.getenv());
  }

  /** Reads the given variables; missing ones take the local-lite defaults (ADR-0001). */
  public static QaConfig from(Map<String, String> env) {
    return new QaConfig(
        uri("SUT_WEB_URL", env.getOrDefault("SUT_WEB_URL", DEFAULT_WEB)),
        uri("SUT_API_URL", env.getOrDefault("SUT_API_URL", DEFAULT_API)),
        optionalUri("GRID_URL", env.get("GRID_URL")),
        env.getOrDefault("WEB", "react").trim().toLowerCase(Locale.ROOT),
        env.getOrDefault("BROWSER", "chrome").trim().toLowerCase(Locale.ROOT),
        parseBugs(env.getOrDefault("AFORO_QA_BUGS", "")),
        optionalUri("TOXIPROXY_URL", env.get("TOXIPROXY_URL")));
  }

  /** Comma-separated defect ids, trimmed, upper-cased, sorted and de-duplicated. */
  public static List<String> parseBugs(String raw) {
    return Arrays.stream(raw.split(","))
        .map(s -> s.trim().toUpperCase(Locale.ROOT))
        .filter(s -> !s.isEmpty())
        .distinct()
        .sorted()
        .toList();
  }

  /** Resolves a path such as {@code /agenda} against the web URL. */
  public URI web(String path) {
    return webUrl.resolve(path);
  }

  /** Resolves a path such as {@code /api/v1/auth/login} against the API URL. */
  public URI api(String path) {
    return apiUrl.resolve(path);
  }

  private static URI uri(String name, String raw) {
    try {
      return URI.create(raw.trim().replaceAll("/+$", ""));
    } catch (IllegalArgumentException e) {
      throw new IllegalArgumentException(name + " must be an http(s) URL, got " + raw, e);
    }
  }

  private static Optional<URI> optionalUri(String name, String raw) {
    return raw == null || raw.isBlank() ? Optional.empty() : Optional.of(uri(name, raw));
  }

  private static void requireLoopback(String name, URI uri) {
    String scheme = uri.getScheme();
    if (scheme == null || !(scheme.equals("http") || scheme.equals("https"))) {
      throw new IllegalArgumentException(name + " must be an http(s) URL, got " + uri);
    }
    if (uri.getHost() == null || !LOOPBACK.contains(uri.getHost().toLowerCase(Locale.ROOT))) {
      throw new IllegalArgumentException(name + " must point at a loopback host, got " + uri);
    }
  }
}
