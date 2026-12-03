# ADR-0005: JDK and tool versions

- Status: accepted
- Date: 2026-12-03

## Context
- The card asks for Java 25 LTS, Maven 3.9 and Selenium 4.3x+. Wave rules: downloads must be pinned,
  hash-checked and from a trusted source.

## Decision
| Tool | Version | Source / check |
|---|---|---|
| JDK (in use) | Eclipse Temurin 25.0.5+2 (winget `EclipseAdoptium.Temurin.25.JDK` 25.0.5.102) | MSI SHA-256 `26599896b3fba3e3017c2e823a3fbb286a8a7b8a76f7dd05069e1a731f514513`, checked by winget |
| JDK (fallback) | Amazon Corretto 25.0.3 (`~/.jdks/corretto-25.0.3`, already on the PC) | Same LTS line; `scripts/jdk.mjs` picks it only when Temurin is absent |
| Maven | 3.9.16 through Maven Wrapper 3.3.4 (only-script) | Wrapper zip SHA-1 `640f7c39…eae56` matched Maven Central; Maven zip SHA-512 matched Central; the wrapper enforces SHA-256 `5af3b743…d89ce` |
| Selenium | 4.54.0 | Maven Central; ChromeDriver resolved by Selenium Manager for the installed Chrome |
| JUnit | 6.1.3 (BOM) | JUnit 6 is the stable line; the card's "5.11+" floor is met |
| AssertJ 3.27.7 · Jackson 3.3.0 · json-schema-validator 3.0.9 · axe-core selenium 4.14.1 · Allure JUnit5 2.35.6 | | Maven Central, latest stable on 2026-12-03 |
| Plugins | compiler 3.16.0 · surefire 3.6.1 · JaCoCo 0.8.16 · Spotless 3.12.0 (google-java-format 2.0.0) · Error Prone 2.53.0 · Checkstyle plugin 3.6.0 (Checkstyle 14.5.0) · enforcer 3.7.0 · exec 3.8.0 | Maven Central |

- Maven 4.0 is still a release candidate, so 3.9.x stays.
- Jackson 3 (`tools.jackson`) because json-schema-validator 3.x is built on it.

## Consequences
- Temurin 25.0.5 is installed at `C:\Program Files\Eclipse Adoptium\jdk-25.0.5.10002-hotspot` (UAC approved
  2026-12-03). The build stays JDK-vendor neutral: `JAVA_HOME` decides, and the node scripts prefer Temurin.
- Selenium Manager downloads ChromeDriver from the Chrome for Testing bucket, which publishes no hash. The
  resolved version is recorded in `evidence/`.
