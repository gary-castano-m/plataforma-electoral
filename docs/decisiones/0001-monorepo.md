# 0001. Un solo repositorio (monorepo)

Fecha: 2026-12-21

## Contexto
La bitácora inicial proponía un repositorio por componente. El proyecto lo desarrolla una sola persona y los componentes cambian juntos (por ejemplo, el formato del CSV del extractor y el backend que lo consume).

## Decisión
Un solo repositorio privado con carpetas `backend/`, `extractor/`, `app/`, `web/`, `infra/` y `docs/`.

## Consecuencias
- Un cambio que toca varias partes queda en un solo commit y un solo pull request.
- Los pipelines de CI se filtran por carpeta para no compilar todo en cada cambio.
- Si el proyecto crece y entra más gente a un componente, se puede separar después conservando su historial.
