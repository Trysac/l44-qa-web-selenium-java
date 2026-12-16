# Security notes (2026-12-16 closure)

| Scanner | Result |
|---|---|
| gitleaks (full history, 14 commits) | 2 findings, accepted (below); 0 after the allowlist in `.gitleaks.toml` |
| osv-scanner (`pom.xml`, transitive) | 3 advisories on httpclient5 5.6.1 and httpcore5 / httpcore5-h2 5.4 (pulled by Selenium 4.54). Fixed by pinning 5.6.3 / 5.4.3 / 5.4.3 in `dependencyManagement`; rescan: no issues; `make ci` still passes |
| semgrep p/security-audit + p/java | only `detect-child-process` in `scripts/*.mjs`, justified below |
| trivy | not run: not installed on this PC (Miguel's item) |

## Accepted
- gitleaks `generic-api-key` at `src/test/resources/aforo/seed.json:6313` and `:6327` (commit cad6632): the `secret` of a "Seed subscription" in the Aforo demo seed, a fake `whsec_` value of the reference app's fixture, used only by tests against a local SUT. Allowlisted by path and exact value, so any other secret still fails.
- semgrep `detect-child-process` in `scripts/run-target.mjs`, `scripts/sut.mjs`, `scripts/install-hooks.mjs`: local task runner and SUT launcher; commands are fixed literals chosen by the Makefile or the script, never user input.
