# L44 · QA web con Selenium (Java)

[English](README.md)

Los 40 escenarios del laboratorio QA L42, escritos en Java 25 con Selenium 4 y WebDriver BiDi, contra el mismo
sistema Aforo (API L01 Spring Boot + web L09 React) y medidos con los mismos defectos sembrados (B11–B20).

Estado: en curso. Ver `SPEC.md`, `docs/adr/` y `STATE.md`.

## Inicio rápido

```sh
make ci        # Spotless, Checkstyle, Error Prone, tests unitarios, umbral JaCoCo
make sut-up    # jar L01 + preview L09 en 24480/24473
make e2e       # los 40 escenarios en Chrome headless
```

Requisitos: JDK 25 (`JAVA_HOME`), Node 22+ (runner del SUT), Chrome, el jar de L01 y un checkout de L09 junto a este repo.

Licencia: MIT.
