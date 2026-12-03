# Journal

## 2026-12-03
- Adopted keystone v2.6.1 (frontend-ui). JDK: Temurin 25.0.5 MSI blocked on UAC; Corretto 25.0.3 in use.
- Maven Wrapper 3.3.4 pinned to Maven 3.9.16 by SHA-256. Error Prone, Checkstyle bans, Spotless, JaCoCo gate.
- SPEC R1–R10 and ADR-0001..0007. Framework in src/main so JaCoCo can gate it (ADR-0006).
- Temurin 25.0.5 installed; the node scripts prefer it, Corretto stays as fallback.
- T2 RED (cad6632) then GREEN: catalog, qa-results writer and JUnit extension, schema validation, catalogue
  coverage check, image comparator, scoreboard (L42 aggregate.py port). `make ci` green, 52 tests, 95.8 %.
- T3: DriverFactory (BiDi, headless, 1280x720, per-scenario downloads), NetworkTap and ConsoleErrors over BiDi,
  Ui waits by data-testid, LoginPage and EventPage, generated TestId (101 ids), Seed and AforoApi, defect guard
  with qa-results suppression. SUT up (L01 :24480, L09 v1.0.5 :24473); smoke e2e green; `make ci` 67 tests.
- T4: 40 scenarios (E2E-001..028, R7-001..012) in nine classes; VerifyCatalogTest in `make ci` (68 tests).
  Control e2e 40/40 passed in 217 s. ADR-0008 (real clock, CDP emulation). R7-011 reload deadlock fixed by
  removing spent BiDi intercepts. Visual baselines for R7-009 at three sizes.
- T5: bench control + B11–B20: 9/10 detected (B17 missed, as L42), 0 false positives, p50 193.8 s, 2549 LOC.
  Scoreboard in docs/scoreboard; docs/selenium-vs-playwright.md. R10 probe e2e added; defect guard checked.
