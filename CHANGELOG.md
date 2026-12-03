# Changelog

All notable changes follow [Keep a Changelog](https://keepachangelog.com/en/1.1.0/) and SemVer.

## [Unreleased]

### Added

- Maven skeleton (Java 25, Maven Wrapper pinned to 3.9.16), Error Prone, Spotless, Checkstyle bans on sleeps,
  implicit waits and fragile locators, JaCoCo gate on `support/`.
- `QaConfig` with the loopback guard; SPEC R1–R10 and ADR-0001..0007.
- Catalog loader, `qa-results.v1` writer and `QaResultsExtension`, schema validation against the pinned L42
  schemas, catalogue coverage check, `ImageComparator`, and the scoreboard tool (port of L42 `aggregate.py`).
- BiDi `DriverFactory`, `NetworkTap`, `ConsoleErrors`, `Ui` waits, Page Components, generated `TestId`,
  seed and API client, and the SUT defect guard that suppresses the results write on mismatch.
- The 40 catalogue scenarios (E2E-001..028, R7-001..012) and `VerifyCatalogTest`; ADR-0008 (real clock, CDP
  media and viewport emulation); R7-009 visual baselines. Control run 40/40 passed.
- Seeded-defect benchmark (control + B11–B20) and `docs/scoreboard/`: 9/10 detected, 0 false positives;
  `docs/selenium-vs-playwright.md`; R10 console-error probe on a real page.
