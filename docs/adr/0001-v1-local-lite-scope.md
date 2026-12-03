# ADR-0001: v1 is local-lite: local Chrome, no Docker, no CI service

- Status: accepted (revisable-por-miguel)
- Date: 2026-12-03

## Context
- The card (§2) asks for Selenium Grid 4 in containers, docker-selenium video, Toxiproxy, a
  Chrome/Firefox/Edge matrix, GitHub Actions and Allure on GitHub Pages.
- Wave 5 rules: no Docker at all, the repo is private (no Actions, no Pages), and the PC is shared with
  other sessions.
- The L42 twin shipped v1 under the same rules, which keeps the comparison fair.

## Decision
- v1 runs the 40 scenarios on a local ChromeDriver (Selenium Manager, headless Chrome) against the same SUT
  runner as L42: the L01 jar plus a pinned L09 clone, on ports 24480/24473.
- `GRID_URL` and `BROWSER=edge|firefox` are wired through `QaConfig` and `DriverFactory`, so the Grid phase only
  needs `docker/grid.yml`.
- Validation is `make ci` with a pre-push hook. The Allure report is generated locally.

## Alternatives
- Grid as plain jars (`selenium-server standalone`) without Docker. Rejected for v1: it adds a JVM daemon and
  proves nothing that the local driver does not, because sessions stay sequential (ADR-0006).
- Run all three browsers locally. Deferred: Edge and Chromium share the engine, and L42 benchmarked Chromium only.

## Consequences
- + Same SUT, same browser engine and same catalogue as L42, so detection and duration numbers compare
  directly.
- − Not shown yet: Grid start-up cost, parallel sessions, cross-browser results, video on failure.
- Revisit when: the Docker phase runs (`odd/tasks/docker-phase.md`).
