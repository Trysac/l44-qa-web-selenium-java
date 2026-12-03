package dev.trysac.qa.driver;

import dev.trysac.qa.support.QaResultsExtension;
import java.lang.annotation.ElementType;
import java.lang.annotation.Retention;
import java.lang.annotation.RetentionPolicy;
import java.lang.annotation.Target;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.extension.ExtendWith;

/** A browser scenario class: tagged {@code e2e} (only {@code make e2e} runs it) and recorded. */
@Target(ElementType.TYPE)
@Retention(RetentionPolicy.RUNTIME)
@Tag("e2e")
@ExtendWith({QaResultsExtension.class, E2eExtension.class})
public @interface E2e {}
