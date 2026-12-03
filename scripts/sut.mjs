#!/usr/bin/env node
// SUT runner (SPEC T4, ADR-0001): L01 Spring Boot jar on :24480 + a pinned L09 clone served by
// `vite preview` on :24473 (proxy mode). One L09 build per defect set: `.sut/l09/dist-<run>`.
//   node scripts/sut.mjs prepare      clone L09 at the pinned tag and npm ci (idempotent)
//   node scripts/sut.mjs up           start API (if down) and web for AFORO_QA_BUGS (default: control)
//   node scripts/sut.mjs web          restart only the web server for AFORO_QA_BUGS
//   node scripts/sut.mjs down         stop everything sut.mjs started
//   node scripts/sut.mjs status
// L01, L09 and r1-aforo-spec are read, never modified.
import { spawn, spawnSync } from "node:child_process";
import { existsSync, mkdirSync, openSync, readFileSync, rmSync, writeFileSync } from "node:fs";
import { javaHome } from "./jdk.mjs";
import { join, resolve, sep } from "node:path";

const ROOT = process.cwd();
const SUT = join(ROOT, ".sut");
const L09_SRC = resolve(process.env.L09_DIR ?? join(ROOT, "../l09-ref-web-react"));
const L09_TAG = process.env.L09_TAG ?? "v1.0.5";
const L09 = join(SUT, "l09");
const JAR = resolve(
  process.env.L01_JAR ?? join(ROOT, "../l01-ref-api-spring-boot/build/libs/l01-ref-api-spring-boot-1.1.0.jar"),
);
const JAVA = process.env.JAVA ?? join(javaHome() ?? "", "bin", process.platform === "win32" ? "java.exe" : "java");
const API_PORT = 24480;
const WEB_PORT = 24473;
const API = `http://127.0.0.1:${API_PORT}`;
const WEB = `http://127.0.0.1:${WEB_PORT}`;
const PIDS = join(SUT, "pids.json");
const win = process.platform === "win32";

const bugs = (process.env.AFORO_QA_BUGS ?? "")
  .split(",")
  .map((s) => s.trim().toUpperCase())
  .filter(Boolean)
  .sort();
for (const b of bugs) if (!/^B(1[1-9]|20)$/.test(b)) fail(`AFORO_QA_BUGS: ${b} is not a web defect (B11..B20)`);
const run = bugs.length ? bugs.join("+") : "control";

function fail(msg) {
  console.error(`sut: ${msg}`);
  process.exit(1);
}

function sh(cmd, args, opts = {}) {
  const r = spawnSync(cmd, args, { stdio: "inherit", shell: win, ...opts });
  if (r.status !== 0) fail(`${cmd} ${args.join(" ")} exited ${r.status}`);
}

const readPids = () => (existsSync(PIDS) ? JSON.parse(readFileSync(PIDS, "utf8")) : {});
const writePids = (p) => writeFileSync(PIDS, `${JSON.stringify(p, null, 2)}\n`, "utf8");

async function up200(url) {
  try {
    const res = await fetch(url, { signal: AbortSignal.timeout(2000) });
    return res.ok;
  } catch {
    return false;
  }
}

async function waitFor(url, seconds, label) {
  const until = Date.now() + seconds * 1000;
  while (Date.now() < until) {
    if (await up200(url)) return;
    await new Promise((r) => setTimeout(r, 500));
  }
  fail(`${label} did not answer ${url} within ${seconds}s (see .sut/logs)`);
}

// Image names the SUT runs under: a stale pid reused by another program after a reboot is left alone.
const SUT_IMAGES = new Set(["java.exe", "node.exe", "cmd.exe"]);

function ownsPid(pid) {
  const out = spawnSync("tasklist", ["/FI", `PID eq ${pid}`, "/FO", "CSV", "/NH"], { encoding: "utf8" }).stdout ?? "";
  const image = out.trim().split(",")[0]?.replaceAll('"', "").toLowerCase();
  return SUT_IMAGES.has(image);
}

function kill(pid) {
  if (!pid) return;
  if (win) {
    if (ownsPid(pid)) spawnSync("taskkill", ["/PID", String(pid), "/T", "/F"], { stdio: "ignore" });
  } else {
    try {
      process.kill(-pid, "SIGTERM");
    } catch {
      /* already gone */
    }
  }
}

function startDetached(name, cmd, args, env, cwd = ROOT) {
  mkdirSync(join(SUT, "logs"), { recursive: true });
  const log = openSync(join(SUT, "logs", `${name}.log`), "w");
  const child = spawn(cmd, args, { cwd, env: { ...process.env, ...env }, detached: true, stdio: ["ignore", log, log], shell: win && name === "web", windowsHide: true });
  child.unref();
  return child.pid;
}

function prepare() {
  mkdirSync(SUT, { recursive: true });
  if (!existsSync(join(L09, ".git"))) {
    if (!existsSync(L09_SRC)) fail(`L09 checkout not found at ${L09_SRC} (set L09_DIR)`);
    sh("git", ["clone", "--quiet", "--branch", L09_TAG, "--depth", "1", `file://${L09_SRC.split(sep).join("/")}`, L09]);
  }
  const head = spawnSync("git", ["-C", L09, "describe", "--tags", "--exact-match"], { encoding: "utf8" }).stdout.trim();
  if (head !== L09_TAG) fail(`.sut/l09 is at ${head || "an untagged commit"}, expected ${L09_TAG}: delete .sut/l09 and retry`);
  if (!existsSync(join(L09, "node_modules"))) sh("npm", ["ci", "--no-audit", "--no-fund"], { cwd: L09 });
}

function build() {
  const out = `dist-${run}`;
  if (existsSync(join(L09, out, "index.html"))) return out;
  const env = { ...process.env, VITE_AFORO_BACKEND: "proxy" };
  if (bugs.length) env.VITE_QA_BUGS = bugs.join(",");
  else delete env.VITE_QA_BUGS;
  sh("npx", ["vite", "build", "--outDir", out, "--emptyOutDir"], { cwd: L09, env });
  return out;
}

async function startApi(pids) {
  if (await up200(`${API}/healthz`)) return;
  if (!existsSync(JAR)) fail(`L01 jar not found at ${JAR} (set L01_JAR)`);
  if (!existsSync(JAVA)) fail(`java not found at ${JAVA} (set JAVA)`);
  pids.api = startDetached("api", JAVA, ["-Xmx384m", "-jar", JAR], {
    AFORO_TEST_MODE: "true",
    AFORO_CLOCK_FIXED: "2027-03-01T12:00:00Z",
    SERVER_PORT: String(API_PORT),
    // Pinned so an ambient SERVER_ADDRESS cannot expose the test-mode token endpoint beyond loopback.
    SERVER_ADDRESS: "127.0.0.1",
  });
  writePids(pids);
  await waitFor(`${API}/healthz`, 120, "L01 API");
}

async function startWeb(pids) {
  kill(pids.web);
  delete pids.web;
  const out = build();
  pids.web = startDetached("web", "npx", ["vite", "preview", "--host", "127.0.0.1", "--outDir", out, "--port", String(WEB_PORT), "--strictPort"], { WEB_PORT: String(WEB_PORT), AFORO_API_URL: API }, L09);
  pids.run = run;
  writePids(pids);
  await waitFor(`${WEB}/`, 60, "L09 preview");
}

const cmd = process.argv[2] ?? "status";
const pids = readPids();
if (cmd === "prepare") prepare();
else if (cmd === "up") {
  prepare();
  await startApi(pids);
  await startWeb(pids);
  console.log(`sut: up — api ${API}, web ${WEB} (${run})`);
} else if (cmd === "web") {
  prepare();
  await startWeb(pids);
  console.log(`sut: web ${WEB} (${run})`);
} else if (cmd === "down") {
  kill(pids.web);
  kill(pids.api);
  rmSync(PIDS, { force: true });
  console.log("sut: down");
} else if (cmd === "status") {
  console.log(JSON.stringify({ api: await up200(`${API}/healthz`), web: await up200(`${WEB}/`), ...pids }));
} else fail(`unknown command ${cmd}`);
