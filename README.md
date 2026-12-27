# Plataforma Electoral

Captura apoyos electorales (por foto, voz o digitación), los valida contra la Registraduría y le muestra al candidato sus apoyos verificados por líder, puesto y localidad. Operación multicampaña para la temporada electoral de 2027 (Cartagena, Bolívar).

## Estructura del repositorio

| Carpeta | Qué hay | Stack |
|---|---|---|
| `backend/` | API: consolidación, clasificación, reportes | Java 21 + Spring Boot 4.2, arquitectura hexagonal |
| `extractor/` | Etapas 1 y 2: carpeta de archivos → CSV de cédulas (OCR y voz) | Python 3.13, Cloud Run en Google Cloud |
| `validador/` | Etapa 4: consulta en la Registraduría con una persona en el captcha | Python 3.13 + Playwright |
| `planilla/` | Planilla imprimible para los líderes (opcional) y su prueba de lectura | Python + ReportLab |
| `app/` | App móvil del candidato | Flutter (Dart) |
| `web/` | Plataforma web de administración | Flutter Web |
| `infra/` | Infraestructura en Google Cloud | Por definir |
| `docs/` | Decisiones técnicas y documentación | Markdown |

## Las 7 etapas del proceso

1. Recepción → 2. Extracción → 3. Consolidación → 4. Validación en la Registraduría → 5. Clasificación → 6. Visualización → 7. Reportes.

Se automatizan la 2, 3, 5 y 7. La 1 (cargar archivos) y la 4 (captcha) tienen una parte humana.

## Cómo empezar

Sigue la guía [docs/entorno-de-desarrollo.md](docs/entorno-de-desarrollo.md) para dejar tu PC listo.

## Reglas del repositorio

- Nunca se suben datos reales de personas (cédulas, nombres, planillas). Para pruebas se usan datos inventados en `*/samples/`.
- Nunca se suben credenciales. Las variables van en `.env` (ignorado por Git); se documentan en `.env.example`.
- Se trabaja en ramas (`feature/...`, `fix/...`) y se integra a `main` con pull request.

## Autor

Gary Castaño ([@gary-castano-m](https://github.com/gary-castano-m)).
