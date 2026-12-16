# QA web with Selenium (Java) — state

## Estado: CERRADO EN CÓDIGO (2026-12-16)

## Falta (Miguel)
- [ ] ADR-0001, ADR-0004, ADR-0007 y ADR-0008 — leerlos en `docs/adr/` y aceptar o revisar — son `revisable-por-miguel`
- [ ] B01–B10 — pedir al autor de L01 el interruptor `AFORO_QA_BUGS` — hasta entonces puntúan `not-run`
- [ ] Keystone: `0xc1-keystone.lock` cambiado por el init en el repo 0xc1-keystone — sesión dueña del keystone — solo ella toca ese repo
- [ ] Visibilidad: el repo es PÚBLICO y se queda así (manifiesto `visibility: public` con `links.repo`); antes los docs decían 'privado' — cualquier cambio es decisión de Miguel
- [ ] Benchmark de navegador completo (`make sut-up`, `make e2e`, `make bugs`, `make scoreboard`) con Chrome, L01 y L09 — no repetido en el cierre
- [ ] Revisión independiente (diff-reviewer) — la lanza el agente padre — un subagente no puede lanzar otros
- [ ] CI Linux — ejecutar `make ci` en Linux — este PC no tiene WSL con Ubuntu
- [ ] trivy — instalar y ejecutar `trivy fs .` — no está instalado en este PC
- [ ] Lista de términos del empleador en el historial — buscar con la lista del `.env` del portafolio (no se lee) — solo Miguel la tiene (aquí solo se comprobó `utp` y emails distintos de Miguel)


Last update: 2026-12-03
Phase: Closed — v1.0.0 on main; closed in code 2026-12-16

## Waiting on Miguel

- See `odd/tasks/l44.md` § needs-miguel.

## Blocked

none

## Next step

- none (L44 closed; 00a queue row marked closed).

## Blocks

| Block | Content | Status | Verify |
| ----- | ------- | ------ | ------ |
| L44 | Selenium Java suite: 40 scenarios, B11–B20 benchmark | done (v1.0.0) | `make ci` |
