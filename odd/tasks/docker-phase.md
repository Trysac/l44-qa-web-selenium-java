# Docker phase (deferred by ADR-0001)

Nothing here runs in v1. Each item lists what it proves and a RAM estimate for this PC.

| Item | What it proves | Estimate |
|---|---|---|
| Selenium Grid 4 hub + Chrome/Firefox/Edge nodes (`docker/grid.yml`, `GRID_URL`) | Cross-browser results, 4 parallel sessions | hub 0.5 GB + 3 nodes × 1.5 GB ≈ 5 GB |
| docker-selenium video recorder | Video attached to failed scenarios in Allure | +0.3 GB per node |
| Toxiproxy between web and API (`TOXIPROXY_URL`) | TCP-level latency/reset faults instead of BiDi intercepts (ADR-0004) | 0.05 GB |
| Compose SUT (L01 + L09 images) | One-command SUT, isolation per run | 1 GB |
| Parallel E2E with per-session organisations | Wall-clock gain vs sequential (ADR-0006) | needs Grid |

Exit: the same 40 scenarios green on Chrome, Firefox and Edge on the Grid; scoreboard row per browser.
