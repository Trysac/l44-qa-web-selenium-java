// ADR-0005: the pinned JDK. JAVA_HOME always wins; otherwise Temurin 25.0.5 (winget MSI), then Corretto 25.0.3.
import { existsSync } from "node:fs";
import { homedir } from "node:os";
import { join } from "node:path";

const CANDIDATES = [
  "C:/Program Files/Eclipse Adoptium/jdk-25.0.5.10002-hotspot",
  join(homedir(), ".jdks", "corretto-25.0.3"),
];

/** @returns {string | undefined} */
export function javaHome(env = process.env) {
  if (env.JAVA_HOME) return env.JAVA_HOME;
  return CANDIDATES.find((dir) => existsSync(dir));
}
