# 0003. OCR local en el prototipo del extractor

- Fecha: 2026-12-24
- Estado: propuesta

## Contexto

La nube del proyecto es Google Cloud ([decisión 0002](0002-google-cloud.md)), con Document AI como punto de partida para el OCR. Falta confirmarlo con una medición frente a Gemini y Cloud Vision. Todos cuestan por uso, necesitan una cuenta configurada y reciben la imagen completa. Un listado de apoyos revela preferencia política, que la [Ley 1581 de 2012](https://www.funcionpublica.gov.co/eva/gestornormativo/norma.php?i=49981) trata como dato sensible, y la revisión jurídica todavía está pendiente.

## Decisión

El prototipo usa RapidOCR, que corre en el computador y no envía datos a nadie. Queda detrás de la interfaz `MotorOCR`, para poder cambiarlo sin tocar las reglas.

## Consecuencias

- Se puede probar ya, gratis y sin cuenta en la nube.
- Lee bien lo impreso, pero no es confiable con letra a mano (mediciones en `extractor/README.md`). Todo lo que viene de una imagen pasa por revisión humana.
- El motor definitivo se elige midiendo, no por la fama: se llena a mano una planilla con datos inventados y se pasa por los tres lectores de Google y por el local. Gana el que deje menos cédulas equivocadas entre las que da por buenas.
- [Cloud Vision](https://docs.cloud.google.com/vision/docs/languages) declara soporte de letra a mano para el alfabeto latino, que es el del español. [Textract](https://aws.amazon.com/textract/faqs), de AWS, solo la declara en inglés. Eso orienta la elección, pero no reemplaza la medición.
- La revisión humana de lo que viene de fotos se mantiene, sea cual sea el motor.
