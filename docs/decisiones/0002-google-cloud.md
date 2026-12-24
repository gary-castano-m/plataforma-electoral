# 0002. Google Cloud en lugar de AWS

Fecha: 2026-12-24

## Contexto
El mapa técnico inicial ponía todo en AWS (Lambda, Textract, Transcribe, RDS, S3, Cognito, SES). La mayoría de los listados que entregan los líderes son **planillas escritas a mano**.

En la primera extracción solo importan dos campos: el **nombre** y la **cédula**. La cédula son solo dígitos, y para leer dígitos escritos a mano el idioma casi no importa. Los nombres sí tienen tildes y la ñ (Peña, Gómez), y ahí un modelo que no conoce el español se equivoca más. Amazon Textract solo declara letra manuscrita en inglés (ver sus [FAQ](https://aws.amazon.com/textract/faqs/)), y Google Cloud la declara también en español (ver los [idiomas de Vision](https://docs.cloud.google.com/vision/docs/languages)). Que un proveedor lo declare no prueba que lea mejor nuestras planillas, así que este punto **no** decide la elección por sí solo.

## Por qué Google Cloud
- **Gemini.** El mapa técnico ya contemplaba Gemini como opción de OCR. Un modelo multimodal puede leer la planilla completa y devolver directamente la tabla de nombre y cédula, en vez de entregar texto suelto que luego hay que ordenar.
- **Una sola nube.** OCR, voz, base de datos y despliegue quedan en el mismo proveedor, con una sola cuenta, una sola factura y un solo sistema de permisos.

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
- **La precisión está por medir.** Antes de comprometer la operación se prueba con un lote de planillas reales (o de prueba escritas a mano) y se mide qué porcentaje de cédulas sale bien con Document AI y con Gemini. Si los números no acompañan, esta decisión se revisa.
