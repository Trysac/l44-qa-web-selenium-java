#!/usr/bin/env node
// Local validation runner (private repo: no GitHub Actions). Every target appends one line to
// devlog/ci.jsonl with the measured duration, the first failed step and the Surefire test counts.
import { execSync, spawnSync } from "node:child_process";
import { appendFileSync, existsSync, mkdirSync, readdirSync, readFileSync, rmSync } from "node:fs";
import { join } from "node:path";
import { javaHome } from "./jdk.mjs";

const target = process.argv[2] ?? "ci";
const win = process.platform === "win32";
// cmd.exe here does not search the current directory (NoDefaultCurrentDirectoryInExePath), so the path is explicit.
const MVN = win ? ".\\mvnw.cmd -B" : "./mvnw -B";
const env = { ...process.env, JAVA_HOME: javaHome() };
// A hand e2e run is named after the SUT build that is up (.sut/pids.json "run"), never "local": the
// scoreboard accepts one run per defect set, and an unnamed control run would be a second control.
if (target === "e2e" && !env.QA_RUN) {
  const pidFile = join(".sut", "pids.json");
  const run = existsSync(pidFile) ? JSON.parse(readFileSync(pidFile, "utf8")).run : undefined;
  if (run) {
    env.QA_RUN = run;
    env.AFORO_QA_BUGS ??= run === "control" ? "" : run;
  }
}
const tool = (main, args = "") => `${MVN} -q compile exec:java -Dexec.mainClass=dev.trysac.qa.tools.${main}${args ? ` "-Dexec.args=${args}"` : ""}`;

/** @type {Record<string, {name: string, cmd: string}[]>} */
const TARGETS = {
  ci: [{ name: "verify", cmd: `${MVN} verify` }],
  e2e: [{ name: "e2e", cmd: `${MVN} -Pe2e test` }],
  "sut-up": [{ name: "sut-up", cmd: "node scripts/sut.mjs up" }],
  "sut-down": [{ name: "sut-down", cmd: "node scripts/sut.mjs down" }],
  bugs: [{ name: "bugs", cmd: "node scripts/bench.mjs" }],
  scoreboard: [{ name: "scoreboard", cmd: tool("Scoreboard", "results docs/scoreboard") }],
  allure: [{ name: "allure", cmd: `${MVN} io.qameta.allure:allure-maven:3.2.0:report` }],
};

const steps = TARGETS[target];
if (!steps) {
  console.error(`Unknown target "${target}". Known: ${Object.keys(TARGETS).join(", ")}`);
  process.exit(2);
}

const git = (args) => {
  try {
    return execSync(`git ${args}`, { stdio: ["ignore", "pipe", "ignore"] }).toString().trim();
  } catch {
    return null;
  }
};

const reports = "target/surefire-reports";
if (steps.some((s) => /verify|e2e/.test(s.name))) rmSync(reports, { recursive: true, force: true });

const started = Date.now();
let failed = null;
for (const step of steps) {
  console.log(`\n-- ${step.name}: ${step.cmd}`);
  const res = spawnSync(step.cmd, { stdio: "inherit", shell: true, env });
  if (res.status !== 0) {
    failed = step.name;
    break;
  }
}

// Surefire writes one TEST-*.xml per class: sum the tests/failures/errors attributes of the root element.
let testsTotal = null;
let testsFailed = null;
if (existsSync(reports)) {
  testsTotal = 0;
  testsFailed = 0;
  for (const f of readdirSync(reports).filter((n) => /^TEST-.*\.xml$/.test(n))) {
    const head = readFileSync(join(reports, f), "utf8").slice(0, 2000);
    const attr = (k) => Number(new RegExp(`<testsuite[^>]*\\s${k}="(\\d+)"`).exec(head)?.[1] ?? 0);
    testsTotal += attr("tests");
    testsFailed += attr("failures") + attr("errors");
  }
}

const minutes = Math.round(((Date.now() - started) / 60000) * 100) / 100;
const local = new Date(Date.now() - 5 * 3600000).toISOString().slice(0, 19);
const line = {
  schema: "devlog.v1",
  type: "ci",
  at: `${local}-05:00`,
  branch: git("rev-parse --abbrev-ref HEAD"),
  sha: git("rev-parse --short HEAD"),
  target,
  conclusion: failed ? "failure" : "success",
  minutes,
  failed_step: failed,
  tests_total: testsTotal,
  tests_failed: testsFailed,
};
if (process.env.DEVLOG_SKIP !== "1") {
  mkdirSync("devlog", { recursive: true });
  appendFileSync("devlog/ci.jsonl", `${JSON.stringify(line)}\n`);
}
console.log(`\n${target}: ${line.conclusion} in ${minutes} min${failed ? ` (failed at ${failed})` : ""}`);
process.exit(failed ? 1 : 0);
