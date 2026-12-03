package dev.trysac.qa.support;

import java.lang.annotation.ElementType;
import java.lang.annotation.Retention;
import java.lang.annotation.RetentionPolicy;
import java.lang.annotation.Target;

/** Ties a JUnit method to one catalogue id such as {@code E2E-001} (SPEC Interface Contracts). */
@Target(ElementType.METHOD)
@Retention(RetentionPolicy.RUNTIME)
public @interface Scenario {

  /** The catalogue id. */
  String value();
}
