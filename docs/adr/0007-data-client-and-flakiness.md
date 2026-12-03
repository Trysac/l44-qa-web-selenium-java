# ADR-0007: Plain HttpClient + Jackson for API setup; no retries

- Status: accepted (revisable-por-miguel)
- Date: 2026-12-03

## Context
- The card asks for DTOs generated from the R1 OpenAPI, and for the u906 flaky detector (retry once) and the u1006
  slow-test report.
- The scenarios call about six endpoints (login, book, create/publish event, reset, PATCH with If-Match).

## Decision
- `support/AforoApi` uses `java.net.http.HttpClient` with Jackson `JsonNode` and a few records. There is no code
  generation.
- No automatic retry: `retries` is always 0, as in both L42 arms, so a flaky failure counts as a failure.
  Flakiness is measured by repeating the control run.
- `qa-results.json` carries each scenario's `duration_ms`. A slow-test list is printed from it.

## Alternatives
- openapi-generator `java`/`native`. Rejected for v1: hundreds of generated classes for six calls, and
  Error Prone and Checkstyle noise.

## Consequences
- + Small, readable setup code. Results are not masked by retries.
- − The DTOs are not checked against the OpenAPI at compile time. Contract drift shows up as a failing scenario.
