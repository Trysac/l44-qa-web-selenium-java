# ADR-0003: No BDD layer

- Status: accepted
- Date: 2026-12-03

## Context
- The card leaves room for Cucumber. The readable spec already exists as `qa/catalog.yaml`: id, title and steps.

## Decision
- Scenarios are plain JUnit methods annotated `@Scenario("<id>")`, with `@DisplayName("<id> <title>")`.
  `verify-catalog` keeps them in step with the catalogue.

## Alternatives
- Cucumber with Gherkin features. Rejected: it adds a second spec that L42 does not have, which skews the LOC and
  duration comparison, and adds glue-code indirection.

## Consequences
- + One source of truth, and a direct LOC comparison with the TypeScript arms.
- − Non-developers read the catalogue rather than executable feature files.
