#!/usr/bin/env node
// Seeded-defect benchmark (SPEC T5, R9): one control run plus one run per web defect B11..B20.
// For each run the L09 web server is restarted on the build of that defect (scripts/sut.mjs caches the builds in
// .sut/l09/dist-<run>) and the suite writes results/selenium/<run>/qa-results.json. A defect run is expected to
// fail scenarios, so its exit code is recorded, not fatal. The web server is left on the control build.
//   node scripts/bench.mjs [B11 B12 ...]
import { spawnSync } from "node:child_process";
import { appendFileSync, existsSync, mkdirSync, readFileSync, rmSync } from "node:fs";
import { homedir } from "node:os";
import { join } from "node:path";

const RUNNER = "selenium";
const CMD = `${process.platform === "win32" ? ".\\mvnw.cmd" : "./mvnw"} -B -Pe2e test`;
const ALL = ["B11", "B12", "B13", "B14", "B15", "B16", "B17", "B18", "B19", "B20"];
const picked = process.argv.slice(2);
for (const b of picked) {
  if (!ALL.includes(b)) {
    console.error(`bench: ${b} is not a web defect (B11..B20)`);
    process.exit(2);
  }
}
const runs = ["control", ...(picked.length ? picked : ALL)];
const base = { ...process.env };
if (!base.JAVA_HOME && existsSync(join(homedir(), ".jdks", "corretto-25.0.3"))) {
  base.JAVA_HOME = join(homedir(), ".jdks", "corretto-25.0.3");
}

function sh(cmd, env) {
  return spawnSync(cmd, { stdio: "inherit", shell: true, env: { ...base, ...env } }).status ?? 1;
}

const local = () => `${new Date(Date.now() - 5 * 3600000).toISOString().slice(0, 19)}-05:00`;
const rows = [];
for (const run of runs) {
  const env = { AFORO_QA_BUGS: run === "control" ? "" : run, QA_RUN: run };
  console.log(`\n== bench ${RUNNER} ${run}`);
  if (sh("node scripts/sut.mjs up", env) !== 0) {
    console.error(`bench: the SUT did not start for ${run}`);
    process.exit(1);
  }
  const out = join("results", RUNNER, run);
  rmSync(out, { recursive: true, force: true });
  const started = Date.now();
  const exit = sh(CMD, env);
  const file = join(out, "qa-results.json");
  let failed = null;
  if (existsSync(file)) failed = JSON.parse(readFileSync(file, "utf8")).scenarios.filter((s) => s.status === "failed").length;
  rows.push({ run, exit, failed, seconds: Math.round((Date.now() - started) / 1000) });
  mkdirSync("devlog", { recursive: true });
  appendFileSync(
    "devlog/bench.jsonl",
    `${JSON.stringify({ schema: "devlog.v1", type: "bench", at: local(), runner: RUNNER, run, exit, failed, seconds: rows.at(-1).seconds })}\n`,
  );
}
sh("node scripts/sut.mjs up", { AFORO_QA_BUGS: "" });

console.log(`\nbench ${RUNNER}:`);
for (const r of rows) console.log(`  ${r.run.padEnd(8)} exit ${r.exit}  failed ${r.failed ?? "no results"}  ${r.seconds}s`);
// The control run must be green (R8); a defect run without results means the defect guard (R6) aborted it.
const control = rows[0];
const missing = rows.filter((r) => r.failed === null).map((r) => r.run);
if (control.exit !== 0 || control.failed !== 0) {
  console.error("bench: the control run is not green");
  process.exit(1);
}
if (missing.length) {
  console.error(`bench: no qa-results for ${missing.join(", ")}`);
  process.exit(1);
}
