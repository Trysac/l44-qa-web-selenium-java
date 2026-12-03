package dev.trysac.qa.api;

import dev.trysac.qa.support.Json;
import java.io.IOException;
import java.io.InputStream;
import java.io.UncheckedIOException;
import java.util.Map;
import tools.jackson.databind.JsonNode;

/** The web app's message catalogues, {@code en} and {@code es}, from the Aforo contract. */
public final class I18n {

  private static final Map<String, JsonNode> CATALOGS = Map.of("en", load("en"), "es", load("es"));

  private I18n() {}

  private static JsonNode load(String lang) {
    try (InputStream in = I18n.class.getResourceAsStream("/aforo/i18n-" + lang + ".json")) {
      if (in == null) {
        throw new IllegalStateException("aforo/i18n-" + lang + ".json is not on the classpath");
      }
      return Json.MAPPER.readTree(in);
    } catch (IOException e) {
      throw new UncheckedIOException(e);
    }
  }

  /** Resolves a dotted key such as {@code nav.agenda}; an unknown key throws. */
  public static String t(String lang, String key) {
    JsonNode catalog = CATALOGS.get(lang);
    if (catalog == null) {
      throw new IllegalArgumentException("no catalogue for " + lang);
    }
    JsonNode node = catalog;
    for (String part : key.split("\\.", -1)) {
      node = node.path(part);
    }
    if (!node.isString()) {
      throw new IllegalArgumentException("unknown i18n key " + key);
    }
    return node.asString();
  }

  /** {@link #t(String, String)} with ICU-style {@code {name}} placeholders replaced. */
  public static String t(String lang, String key, Map<String, ?> params) {
    String text = t(lang, key);
    for (Map.Entry<String, ?> p : params.entrySet()) {
      text = text.replace("{" + p.getKey() + "}", String.valueOf(p.getValue()));
    }
    return text;
  }
}
