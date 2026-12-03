#!/bin/sh
# Fallback for machines without GNU make: same targets as the Makefile.
# Usage: ./make <target>   (PowerShell: .\make.cmd <target>)
if command -v make >/dev/null 2>&1; then exec make "$@"; fi
target="${1:-help}"
case "$target" in
  setup) exec node scripts/install-hooks.mjs ;;
  report) exec node scripts/devlog-report.mjs ;;
  clean) rm -rf target ;;
  help) grep -hE '^[a-zA-Z_-]+:.*## ' Makefile | sed 's/:.*## /\t/' ;;
  *) for arg in "$@"; do case "$arg" in AFORO_QA_BUGS=*) export "$arg" ;; esac; done
     exec node scripts/run-target.mjs "$target" ;;
esac
