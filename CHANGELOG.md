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
