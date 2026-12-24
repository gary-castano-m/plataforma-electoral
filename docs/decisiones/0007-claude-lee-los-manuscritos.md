# 0007. Claude lee los listados escritos a mano

- Fecha: 2026-12-24
- Estado: aceptada

## Contexto

La mayoría de los listados llegan a mano, en el formato que cada líder ya usa. El OCR local acertó 48 de 64 cédulas de una planilla real, y como se equivoca estando seguro, todo terminaba en revisión.

Un OCR reconoce cada trazo por separado. Claude puede comparar: si en el resto de la hoja esa persona le pone raya al 7, un trazo sin raya es un 1.

Con esa planilla de 29 hojas, dos lecturas separadas de Claude escribieron la misma cédula, sin dígitos dudosos, en 249 de 266 personas. Eso mide si coinciden, no si aciertan. Para medir el acierto, una persona escribió las 23 cédulas de 3 de esas hojas: Claude acertó 23 y el OCR local 12. En una de ellas, la persona había digitado un 0 y al volver a mirar lo cambió por el 5 que leyó Claude. Con una muestra de ese tamaño, el error real todavía podría llegar a cerca del 12 %, así que no es un porcentaje para prometer.

## Decisión

- Claude lee los manuscritos y las fotos. Lo digital (Word, Excel, PDF con texto) se extrae directo, y el OCR local queda para lo impreso.
- Es un módulo por lotes, no un agente: entra la carpeta de un líder y siempre siguen los mismos pasos. Así se puede probar y repetir.
- Cada hoja se lee dos veces por separado, y las dudas, una tercera. Lo que siga dudoso va a revisión con el motivo.
- Por ahora las lecturas se hacen en una sesión de Claude Code. En la plataforma final las hará la API, con las mismas instrucciones y el mismo cruce.

## Consecuencias

- Hay menos trabajo de revisión y no hace falta que los líderes cambien de formato.
- Las imágenes salen hacia Anthropic. Solo se procesan listados con autorización, y la revisión jurídica de la Ley 1581 sigue pendiente.
- Las lecturas las hace el mismo modelo, así que pueden repetir un error. Por eso se conservan las reglas, la revisión humana y la medición con muestras.
- La sesión depende de que alguien la inicie. Automatizarla exige la API, que cobra por uso.
- La comparación con Google queda en pausa. El lector sigue siendo intercambiable si más adelante conviene medirlo.
