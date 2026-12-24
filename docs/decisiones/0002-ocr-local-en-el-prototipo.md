# 0002. OCR local en el prototipo del extractor

- Fecha: 2026-12-24
- Estado: propuesta

## Contexto

El mapa técnico deja abierto el OCR: Textract o Gemini. Ambos cuestan por uso, necesitan una cuenta configurada y reciben la imagen completa. Un listado de apoyos revela preferencia política, que la [Ley 1581 de 2012](https://www.funcionpublica.gov.co/eva/gestornormativo/norma.php?i=49981) trata como dato sensible, y la revisión jurídica todavía está pendiente.

## Decisión

El prototipo usa RapidOCR, que corre en el computador y no envía datos a nadie. Queda detrás de la interfaz `MotorOCR`, para poder cambiarlo sin tocar las reglas.

## Consecuencias

- Se puede probar ya, gratis y sin AWS.
- Lee bien lo impreso, pero no es confiable con letra a mano (mediciones en `extractor/README.md`). Todo lo que viene de una imagen pasa por revisión humana.
- Antes de elegir el motor definitivo hay que comparar con las mismas planillas. Según sus [preguntas frecuentes](https://aws.amazon.com/textract/faqs), Textract solo reconoce letra a mano en inglés: puede servir para los números, pero hay que medirlo con nombres en español.
