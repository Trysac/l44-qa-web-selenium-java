#!/usr/bin/env node
// Installs the git pre-push hook that runs `make ci` (no CI service on a private repo). Idempotent.
import { chmodSync, copyFileSync, existsSync, mkdirSync } from "node:fs";

if (!existsSync(".git")) {
  console.error("Not a git checkout: run from the repository root.");
  process.exit(1);
}
mkdirSync(".git/hooks", { recursive: true });
copyFileSync("scripts/git-hooks/pre-push", ".git/hooks/pre-push");
chmodSync(".git/hooks/pre-push", 0o755);
console.log("installed .git/hooks/pre-push");
