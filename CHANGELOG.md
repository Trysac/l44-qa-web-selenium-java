# Changelog

All notable changes follow [Keep a Changelog](https://keepachangelog.com/en/1.1.0/) and SemVer.

## [Unreleased]

## [1.0.0] - 2026-12-03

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

### Fixed

- Checkstyle bans every `TimeUnit` sleep form, static imports included.
- Scenario setup failures (SUT down, driver or reset error) suppress qa-results, so an outage is never scored as
  a detection.
- The scoreboard scores one run per defect build against one control, and rejects duplicate runs, runs with
  more than one defect, and defect runs without a control.
- `make e2e` names its run after the SUT build that is up, instead of adding a second control run.
- E2E-015 waits until the role is known before it checks that role-gated links are absent.
- `sut.mjs down` stops only the processes it started; vite preview binds to 127.0.0.1; `jdk.mjs` finds Temurin 25.
- The run name is validated before it names a results folder.
- NetworkTap: a throwing handler fails its held request and still releases the intercept; close drops the
  intercept before stopping the workers.
