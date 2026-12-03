# Contributing

- Branch `feat/*`, conventional commits, merge `--no-ff` into main.
- `make ci` must pass locally before push (pre-push hook); there is no hosted CI.
- Never edit `qa/` by hand: it is a pinned copy of L42 v1.0.0 (`qa/SOURCE`).
- Tests never sleep and never use implicit waits; locators are test id, role or accessible name (Checkstyle).
