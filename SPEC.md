# SPEC: l44-qa-web-selenium-java-v1 (local-lite)

## Goal / Why
- Run the L42 catalogue (40 Aforo web scenarios, qa-catalog.v1 1.0.0) in Java 25 + Selenium 4 against the same
  SUT pair as L42 (L01 Spring Boot + L09 React), and score how many seeded web defects (B11–B20) it detects.
- Show Selenium "done right" in 2026: Page Components, explicit waits only, WebDriver BiDi for network and
  console, schema-checked `qa-results.v1`, and an honest comparison with the L42 Playwright and Cypress arms.

## Out of Scope (v1, ADR-0001, revisable-por-miguel)
- Docker of any kind: Selenium Grid 4, docker-selenium video, Toxiproxy, compose SUT (`odd/tasks/docker-phase.md`).
- GitHub Actions and GitHub Pages: the repo is private, so `make ci` runs locally; the Allure report is built
  locally only.
- The Firefox/Edge matrix on a Grid. The suite runs on local Chrome; `BROWSER=edge|firefox` is wired up but not
  benchmarked.
- Twin front ends (L10/L11), the nightly flakiness series, the UI-mutation patch.
- API defects B01–B10: L01 has no `AFORO_QA_BUGS` switch, so they are scored `not-run`, as in L42.
- openapi-generator DTOs, the u906 flaky detector and the u1006 slow-test report (ADR-0007).

## Interface Contracts
- `qa/{catalog,bugs,users}.yaml` and `qa/schemas/*.json`: copied byte-for-byte from L42 tag v1.0.0, commit
  38af3ea. The copy is pinned in `qa/SOURCE` and checked by `make ci` (`VerifyQaSourceTest`).
- `src/test/resources/aforo/{seed,i18n-en,i18n-es,testids}.json`: data from r1-aforo-spec v2.0.2, taken through
  L42's vendored `@aforo/e2e`. Pinned with sha256 values in `src/test/resources/aforo/SOURCE`.
- Every scenario is one JUnit method with `@Tag("e2e")`, `@Scenario("<id>")` and a `@DisplayName` that starts with
  the id.
- `results/selenium/<run>/qa-results.json` (qa-results.v1, `runner: "selenium"`, `suite: "l42"`) is written by
  `QaResultsExtension`, which implements `TestWatcher` and `AfterAllCallback`, and is validated against the schema
  before it is written.
- `make ci | e2e | sut-up | sut-down | bugs | scoreboard | report` (Makefile, with `./make` and `make.cmd`
  fallbacks).
- Env: `SUT_WEB_URL`, `SUT_API_URL` (defaults `http://127.0.0.1:24473`, `http://127.0.0.1:24480`), `GRID_URL`,
  `WEB`, `BROWSER`, `AFORO_QA_BUGS`, `TOXIPROXY_URL`. `QaConfig` refuses non-loopback hosts.

## Requirements
- R1 GIVEN the catalogue WHEN `verify-catalog` runs THEN it MUST fail if a catalogue id has no `@Scenario`
  method, has more than one, or a method carries an id that is not in the catalogue.
- R2 GIVEN an E2E run WHEN it ends THEN `QaResultsExtension` SHALL write a schema-valid qa-results.v1 file with
  one entry per catalogue id. An id that did not run is `not-run`.
- R3 GIVEN results with an unknown id, another catalogue version or a schema error WHEN the scoreboard runs
  THEN it MUST exit 2 and name the file and the reason.
- R4 GIVEN any configuration WHEN a SUT, Grid or Toxiproxy URL is not a loopback http(s) URL THEN the run MUST
  abort before a browser starts.
- R5 GIVEN the sources WHEN Checkstyle runs THEN `Thread.sleep`, `TimeUnit.*.sleep`, non-zero implicit waits,
  `By.xpath` and `By.className` MUST fail the build.
- R6 GIVEN a run with `AFORO_QA_BUGS` WHEN the web build's `<html data-qa-bugs>` differs THEN every scenario MUST
  abort before its first step.
- R7 GIVEN the `support/` package WHEN unit tests run THEN JaCoCo line coverage SHALL be ≥ 85 %.
- R8 GIVEN the control build (L09 v1.0.5) WHEN the E2E suite runs on Chrome THEN ≥ 38 of 40 scenarios SHALL pass
  (target 40) and none SHALL fail. Any id not supported is documented with its reason.
- R9 GIVEN control plus one run per B11–B20 THEN `docs/scoreboard/` SHALL report coverage, detected/10,
  control false positives, p50 duration and LOC for `selenium`, next to the pinned L42 figures.
- R10 GIVEN any scenario WHEN the browser logs an unexpected JavaScript error (BiDi `log.entryAdded`, level
  error) THEN the scenario MUST fail. Expected fault-injection noise is allow-listed per scenario.

## Task plan (atomic)
- [ ] T1 (R4,R5) Maven skeleton, wrapper, QaConfig, Checkstyle rules, devlog and tracking — verify: `make ci`
- [ ] T2 (R1,R2,R3,R7) Catalog, results writer, schema validation, verify-catalog, ImageComparator, scoreboard,
  with unit tests RED then GREEN — verify: `make ci`
- [ ] T3 (R6,R10) Driver factory, BiDi network and console capture, Conditions, Page Components, API client,
  defect guard — verify: `make e2e` (smoke)
- [ ] T4 (R8) The 40 scenarios — verify: `make sut-up && make e2e`
- [ ] T5 (R9) Benchmark control + B11–B20, scoreboard, comparison with L42 — verify: `make bugs && make scoreboard`
- [ ] T6 Docs, reviews, v1.0.0 — verify: `make ci`

## Invariants
- L01, L09, L42 and r1-aforo-spec are read, never modified.
- No sleeps. Implicit wait is zero. Locators use test id, role or accessible name.
- Results hold synthetic seed data only. No secret is committed. The repo stays private.
