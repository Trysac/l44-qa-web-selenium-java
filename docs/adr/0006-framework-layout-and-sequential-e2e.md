# ADR-0006: Framework in src/main, one browser per scenario, sequential E2E

- Status: accepted
- Date: 2026-12-03

## Context
- The card puts everything under `src/test/java` and asks for JUnit parallel execution with four sessions.
- JaCoCo's report goal only measures `target/classes`. The L42 scenarios reset one shared SUT
  (`POST /__test__/reset`) before each test.

## Decision
- Framework code (`config`, `support`, `bidi`, `components`, `tools`) lives in `src/main/java`, under JaCoCo.
  Scenarios (`steps`) and unit tests live in `src/test/java`.
- Each scenario gets a fresh ChromeDriver, which matches Playwright's fresh context per test.
- E2E scenarios run sequentially: one SUT and one reset per test. Unit tests may run in parallel
  (`junit-platform.properties`).

## Alternatives
- Parallel E2E with per-test organisations. Rejected for v1: the seed has fixed organisations, and L42 also ran
  one worker.

## Consequences
- + Coverage gate on the framework. Results are deterministic and comparable with L42 (both use one worker).
- − Wall-clock time is not optimised. Parallel sessions belong to the Grid phase.
