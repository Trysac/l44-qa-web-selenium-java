# L44 · QA web with Selenium (Java)

[Español](README.es.md)

The 40 scenarios of the L42 QA lab, written in Java 25 with Selenium 4 and WebDriver BiDi, run against the same
Aforo system under test (L01 Spring Boot API + L09 React web) and scored on the same seeded web defects (B11–B20).

Status: v1.0.1, closed. The 40 scenarios ran in Chrome on 2026-12-03 and caught 9 of the 10 seeded web defects
([scoreboard](docs/scoreboard/scoreboard.md)). The browser run needs the `l09` web client, which is private for now.

## Quick start

```sh
make ci        # Spotless, Checkstyle, Error Prone, unit tests, JaCoCo gate
make sut-up    # L01 jar + L09 preview on 24480/24473
make e2e       # the 40 scenarios on headless Chrome
```

Requirements: JDK 25 (`JAVA_HOME`), Node 22+ (SUT runner), Chrome, the L01 jar and an L09 checkout next to this repo.

License: MIT.

## How to verify

```sh
make setup   # git pre-push hook (runs make ci)
make ci      # Spotless, Checkstyle, Error Prone, 73 unit tests, JaCoCo >= 85 % on support/ (about 20 s once Maven artifacts are cached)
```

Result on 2026-12-16 (Windows, JDK 25, main PC): `make ci` passes, 73 tests, 0 failures. The browser benchmark (`make sut-up`, `make e2e`, `make bugs`, `make scoreboard`) needs Chrome, the L01 jar and an L09 build and was not re-run at closure; the recorded result is `docs/scoreboard/scoreboard.md`.
