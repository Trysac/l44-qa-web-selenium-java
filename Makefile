# L44 · QA web with Selenium (Java) — local gate and lab commands (private repo: no CI service).
# Every recipe goes through scripts/run-target.mjs, which logs one line to devlog/ci.jsonl.
# Without GNU make: ./make <target> (Git Bash) or .\make.cmd <target> (PowerShell).
SHELL := /bin/sh
.DEFAULT_GOAL := help
NODE ?= node
RUN := $(NODE) scripts/run-target.mjs

.PHONY: help setup ci e2e sut-up sut-down bugs scoreboard allure report clean

help: ## List targets
	@grep -hE '^[a-zA-Z_-]+:.*?## ' $(MAKEFILE_LIST) | awk 'BEGIN{FS=":.*?## "}{printf "  %-11s %s\n", $$1, $$2}'

setup: ## Install the git pre-push hook (runs make ci)
	$(NODE) scripts/install-hooks.mjs

ci: ## Local gate: Spotless, Checkstyle, Error Prone, unit tests, JaCoCo >= 85 % on support/
	$(RUN) ci

e2e: ## The 40 browser scenarios against the running SUT (AFORO_QA_BUGS=Bxx for a defect run)
	$(RUN) e2e

sut-up: ## Start the L01 jar + L09 preview on 244xx (AFORO_QA_BUGS selects the L09 build)
	$(RUN) sut-up

sut-down: ## Stop the SUT processes started by sut-up
	$(RUN) sut-down

bugs: ## Benchmark: control + B11..B20
	$(RUN) bugs

scoreboard: ## Aggregate results/ into docs/scoreboard/scoreboard.{json,md}
	$(RUN) scoreboard

allure: ## Allure HTML report from target/allure-results (local only)
	$(RUN) allure

report: ## Write docs/development-report.md from devlog/*.jsonl
	$(NODE) scripts/devlog-report.mjs

clean: ## Remove build outputs (keeps results/)
	rm -rf target
