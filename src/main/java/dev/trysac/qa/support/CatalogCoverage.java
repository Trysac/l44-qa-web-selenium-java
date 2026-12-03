package dev.trysac.qa.support;

import java.lang.reflect.Method;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;
import org.junit.platform.commons.support.ReflectionSupport;

/**
 * verify-catalog (SPEC R1): every catalogue id has exactly one {@link Scenario} method and every
 * method carries a catalogue id.
 */
public final class CatalogCoverage {

  private CatalogCoverage() {}

  /**
   * Lists the problems, catalogue ids first in catalogue order, then unknown ids sorted.
   *
   * @param ids the catalogue ids
   * @param methods scenario id to the methods ({@code Class#method}) that carry it
   */
  public static List<String> problems(List<String> ids, Map<String, List<String>> methods) {
    List<String> out = new ArrayList<>();
    for (String id : ids) {
      List<String> found = methods.getOrDefault(id, List.of());
      if (found.isEmpty()) {
        out.add(id + " has no @Scenario method");
      } else if (found.size() > 1) {
        out.add(id + " has " + found.size() + " @Scenario methods: " + String.join(", ", found));
      }
    }
    new TreeMap<>(methods)
        .forEach((id, found) -> {
          if (!ids.contains(id)) {
            out.add(id + " (" + String.join(", ", found) + ") is not in the catalogue");
          }
        });
    return out;
  }

  /** Finds the {@link Scenario} methods of every class in a package, nested classes included. */
  public static Map<String, List<String>> scan(String pkg) {
    Map<String, List<String>> out = new TreeMap<>();
    for (Class<?> c : ReflectionSupport.findAllClassesInPackage(pkg, x -> true, n -> true)) {
      for (Method m : c.getDeclaredMethods()) {
        Scenario s = m.getAnnotation(Scenario.class);
        if (s != null) {
          out.computeIfAbsent(s.value(), k -> new ArrayList<>())
              .add(c.getName() + "#" + m.getName());
        }
      }
    }
    out.values().forEach(l -> l.sort(Comparator.naturalOrder()));
    return out;
  }
}
