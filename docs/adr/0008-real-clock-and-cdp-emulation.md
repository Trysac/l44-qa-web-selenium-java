# ADR-0008: Real clock for polling scenarios; CDP for media and viewport emulation

- Status: accepted (revisable-por-miguel)
- Date: 2026-12-03

## Context
- L42 drives the page clock (`page.clock.install/runFor/setFixedTime`) in E2E-009, R7-003 and R7-009.
- Selenium 4.54 has no clock control in WebDriver Classic or BiDi. A script that overrides timers before the
  app starts would need a BiDi preload script, but Selenium's Java API for it is still beta.
- Playwright's `emulateMedia({colorScheme})` and `setViewportSize` have no WebDriver equivalent either.

## Decision
- Polling scenarios (E2E-009, R7-003) wait for the real 10 s availability polls, within `Steps.ONE_POLL` = 16 s.
- `prefers-color-scheme` and viewport sizes go through Chrome DevTools Protocol (`HasCdp`):
  `Emulation.setEmulatedMedia` and `Emulation.setDeviceMetricsOverride`. The CDP calls work in Chrome only.
- R7-009 (visual) uses the real clock. It shoots screens with no relative time (login, agenda, event detail,
  my bookings), with viewport screenshots and PNG baselines in `src/test/resources/visual`.

## Alternatives
- BiDi preload script with a fake `Date` and `setInterval`. Rejected for v1: beta API, and it would test a
  patched page, not the real one.
- Window resize instead of device metrics. Rejected: the window size includes browser chrome, so the viewport
  would not match L42's sizes.

## Consequences
- + The page runs unpatched. The code is simple.
- − Each polling scenario adds about 10–20 s to the e2e run. The CDP parts tie these scenarios to Chrome.
- − Visual baselines are machine-specific (fonts, GPU). They are regenerated with `UPDATE_SNAPSHOTS=1`.
