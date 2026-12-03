# ADR-0002: Explicit waits only; implicit wait fixed at zero

- Status: accepted
- Date: 2026-12-03

## Context
- Most flakiness in legacy Selenium suites comes from `Thread.sleep` and from mixing implicit and explicit waits.
  Mixing them makes the timeouts add up unpredictably.

## Decision
- `DriverFactory` sets `implicitlyWait(Duration.ZERO)`. Every wait is a `WebDriverWait` on a named condition in
  `support/Conditions` (for example `toastVisible`, `textIs`, `ariaBusyFalse`, `urlEndsWith`).
- Checkstyle fails on `Thread.sleep`, `TimeUnit.*.sleep`, non-zero implicit waits, `By.xpath` and `By.className`
  (SPEC R5).
- Time-driven scenarios (the 10 s availability poll) wait on the visible change with a bounded timeout. They do
  not sleep.

## Alternatives
- FluentWait everywhere with polling tuned per call. Rejected: `WebDriverWait` already is a FluentWait, and named
  conditions read better.

## Consequences
- + A failed wait names the condition that did not hold.
- − Each new UI behaviour needs a condition. The number of custom conditions is reported (card §11).
