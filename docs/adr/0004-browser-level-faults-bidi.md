# ADR-0004: Network faults through WebDriver BiDi, not Toxiproxy, in v1

- Status: accepted (revisable-por-miguel)
- Date: 2026-12-03

## Context
- E2E-011, R7-002, R7-003, R7-005 and R7-011 need aborted, slow or forged responses. The card asks for
  Toxiproxy for a fair comparison with L42.
- L42 v1 injected the same faults at browser level (`page.route`, `cy.intercept`, L42 ADR-0004) because Toxiproxy
  needs Docker.

## Decision
- Use the BiDi `network` module (`Network.addIntercept(BEFORE_REQUEST_SENT)`): `failRequest` for "API down",
  `provideResponse` for forged 401/409/503, and a held request released by the test thread for latency. The same
  module records request headers (Idempotency-Key, If-None-Match, Accept-Language) for assertions.
- Console errors come from BiDi `log.entryAdded` (SPEC R10).

## Alternatives
- Toxiproxy binary without Docker. Rejected for the same reasons as L42: an extra daemon, and nothing gained for
  UI assertions.
- A CDP `Fetch` domain. Rejected: Chromium-only; BiDi is the W3C path that Firefox also speaks.

## Consequences
- + Same fault model as both L42 arms, deterministic, no extra process.
- − TCP-level resets are not exercised. Revisit in the Docker phase.
