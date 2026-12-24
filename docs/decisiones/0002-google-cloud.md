# 0002. Google Cloud en lugar de AWS

Fecha: 2026-12-24

## Contexto
El mapa técnico inicial ponía todo en AWS (Lambda, Textract, Transcribe, RDS, S3, Cognito, SES). La mayoría de los listados que entregan los líderes son **planillas escritas a mano en español**, así que el OCR de letra manuscrita en español es el requisito que más pesa en la elección.

Amazon Textract solo declara reconocimiento de letra manuscrita en inglés (ver sus [FAQ](https://aws.amazon.com/textract/faqs/)). Google Cloud (Vision y Document AI) reconoce letra manuscrita en español (ver los [idiomas de Vision](https://docs.cloud.google.com/vision/docs/languages)).

## Decisión
La plataforma se construye en Google Cloud:

| Antes (AWS) | Ahora (Google Cloud) |
|---|---|
| Textract | Document AI (OCR) |
| Transcribe | Speech-to-Text |
| Lambda | Cloud Run |
| RDS PostgreSQL | Cloud SQL para PostgreSQL |
| S3 | Cloud Storage |
| Cognito | Identity Platform |
| SES | Proveedor de correo por definir |

El stack de código no cambia: Java 21 + Spring Boot, Python, Flutter y PostgreSQL.

## Consecuencias
- Las herramientas locales cambian: se usa Google Cloud CLI (`gcloud`) en vez de AWS CLI y SAM.
- Falta elegir la región. Google Cloud no tiene región en Colombia, y Document AI solo está en algunas ubicaciones, así que se decide al crear el proyecto.
- Hay que medir la precisión con planillas reales antes de comprometer la operación.
