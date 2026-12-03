# Selenium (Java) vs Playwright and Cypress (L42)

Same 40 catalogue scenarios (qa-catalog.v1 1.0.0), same SUT pair (L01 API + L09 v1.0.5 web), one L09 build per
web defect (`VITE_QA_BUGS=<id>`), Chrome desktop only. Selenium runs here with `make bugs && make scoreboard`;
the L42 figures are pinned from `qa/l42/scoreboard.json` (L42 v1.0.0). Table: `docs/scoreboard/scoreboard.md`.

## Result

| Runner | Coverage | Detected (web) | False positives (control) | p50 run s | Wall clock p50 s | Test LOC |
|---|---|---|---|---|---|---|
| Playwright 1.65.1 | 40/40 | 9/10 | 0 | 73.9 | 76 | 855 |
| Cypress 16.5.0 (Electron) | 40/40 | 9/10 | 0 | 96.9 | 136 | 1052 |
| Selenium 4.54.0 (Java 25, BiDi) | 40/40 | 9/10 | 0 | 193.8 | 210 | 2549 |

- Selenium passes 40/40 on control, with no id unsupported (SPEC R8 asked for at least 38).
- It detects the same nine defects as both L42 arms and misses B17, for the reason L42 documents: the seed
  points `aria-labelledby` at an empty span, Chromium keeps the button text as its name, and axe stays clean.
- Under B16 the visual scenario R7-009 also fails: the defect changes how times are shown on the event detail
  screen, and that screen is one of the visual baselines. This is a real second detection, not noise.
- B01–B10 (API) are `not-run`, as in L42: L01 has no defect switch yet.

## Why Selenium is slower

- **No clock control.** Playwright installs a fake clock (`page.clock`) and jumps over the 10 s availability
  poll. Selenium 4.54 has no clock API, so E2E-009 and R7-003 wait for real polls (ADR-0008), about 10–20 s each.
- **A new browser per scenario.** Each scenario starts its own ChromeDriver session, for clean isolation.
  Playwright reuses one browser and opens a fresh context per test, which takes milliseconds.
- **Waits over the wire.** Each explicit wait polls through WebDriver HTTP calls. Playwright's auto-waiting runs
  inside the browser.

## Why there is more code

- The scoreboard counts `steps`, `components`, `bidi`, `driver` and `api` (`Scoreboard.LOC_ROOTS`). Playwright
  ships equivalents of most of these. Here they are written by hand:
  - the BiDi network tap (holding, mocking and failing requests);
  - the console-error collector (R10);
  - page components and explicit waits by `data-testid`;
  - the driver factory and the JUnit extension.
- The scenario classes alone (`steps`) are about 1 300 non-blank lines. Java's types, imports and builders
  make them about 1.5 times longer than the TypeScript specs.
- The reusable framework (catalogue, results writer, schema check, image comparator, scoreboard) sits in
  `src/main` and is not counted. JaCoCo gates it at ≥ 85 % line coverage.

## What needed workarounds

| Need | Playwright | Selenium 4.54 here |
|---|---|---|
| Mock or fail a request | `page.route` | BiDi `network.addIntercept` + `provideResponse` / `failRequest` (`NetworkTap`) |
| Read a request body | `request.postData()` | Not in BiDi: assert the API state instead (ADR-0004) |
| Fake clock | `page.clock` | None: wait for real polls (ADR-0008) |
| Color scheme, viewport | `emulateMedia`, `setViewportSize` | CDP `Emulation.*` (Chrome only) |
| Reload after a mocked request | works | Remove the intercept first, or ChromeDriver deadlocks (LESSONS) |
| Visual baselines | `toHaveScreenshot` | `ImageComparator` over viewport screenshots, machine-specific PNGs |

## When to choose which

- **Selenium (Java):** for a team whose stack is already the JVM, or that needs a W3C standard and real browsers
  through a Grid. Expect slower runs and more support code.
- **Playwright:** for speed and built-in control of the network and the clock. It catches the same defects
  with about a third of the code.
