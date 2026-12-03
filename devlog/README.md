# devlog — how L44 was built

Schema `devlog.v1`. Every line is measured; estimates carry `"estimated": true` and the method.

| File | Content | Written by |
|---|---|---|
| `sessions.jsonl` | One line per work session | the agent, at session close |
| `errors.jsonl` | One line per error or rework that cost time | the agent, when fixed |
| `phases.jsonl` | One line per closed phase | the agent, at phase close |
| `ci.jsonl` | One line per local validation | `scripts/run-target.mjs` |
| `bench.jsonl` | One line per benchmark run | `scripts/bench.mjs` |
| `journal.md` | Short daily diary | the agent |

Report: `node scripts/devlog-report.mjs` → `docs/development-report.md`. Dates use `-05:00`.
