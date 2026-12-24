# 0003. OCR local en el prototipo del extractor

- Fecha: 2026-12-24
- Estado: vigente para listados impresos y digitales; para letra a mano la reemplaza la [decisión 0007](0007-claude-lee-los-manuscritos.md)

## Contexto

La nube del proyecto es Google Cloud ([decisión 0002](0002-google-cloud.md)), con Document AI como punto de partida para el OCR. Falta confirmarlo con una medición frente a Gemini y Cloud Vision. Todos cuestan por uso, necesitan una cuenta configurada y reciben la imagen completa. Un listado de apoyos revela preferencia política, que la [Ley 1581 de 2012](https://www.funcionpublica.gov.co/eva/gestornormativo/norma.php?i=49981) trata como dato sensible, y la revisión jurídica todavía está pendiente.

## Decisión

El prototipo usa RapidOCR, que corre en el computador y no envía datos a nadie. Queda detrás de la interfaz `MotorOCR`, para poder cambiarlo sin tocar las reglas.

## Consecuencias

- Se puede probar ya, gratis y sin cuenta en la nube.
- Lee bien lo impreso, pero no es confiable con letra a mano (mediciones en `extractor/README.md`). Todo lo que viene de una imagen pasa por revisión humana.
- El motor definitivo se elige midiendo, no por la fama: se llena a mano una planilla con datos inventados y se pasa por el lector local y los de Google. Textract, de AWS, queda como comparación opcional.
- En la primera extracción importan dos datos, el nombre y la cédula, y se miden por separado: cuántas cédulas salen exactas y cuántos nombres salen bien. Pesa más la cédula, porque un dígito malo apunta a otra persona. Gana el que deje menos cédulas equivocadas entre las que da por buenas.
- El idioma casi no afecta a los dígitos; donde puede notarse es en los nombres, por las tildes y la ñ. [Cloud Vision](https://docs.cloud.google.com/vision/docs/languages) declara letra a mano para el alfabeto latino y [Textract](https://aws.amazon.com/textract/faqs) solo en inglés, pero eso no dice cuál lee mejor los números.
- La revisión humana de lo que viene de fotos se mantiene, sea cual sea el motor.
