# L44 · QA web with Selenium (Java)

[Español](README.es.md)

The 40 scenarios of the L42 QA lab, written in Java 25 with Selenium 4 and WebDriver BiDi, run against the same
Aforo system under test (L01 Spring Boot API + L09 React web) and scored on the same seeded web defects (B11–B20).

Status: in progress. See `SPEC.md`, `docs/adr/` and `STATE.md`.

## Quick start

```sh
make ci        # Spotless, Checkstyle, Error Prone, unit tests, JaCoCo gate
make sut-up    # L01 jar + L09 preview on 24480/24473
make e2e       # the 40 scenarios on headless Chrome
```

Requirements: JDK 25 (`JAVA_HOME`), Node 22+ (SUT runner), Chrome, the L01 jar and an L09 checkout next to this repo.

License: MIT.
