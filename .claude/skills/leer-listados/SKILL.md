---
name: leer-listados
description: Archiva por campaña, líder y fecha los listados que entregan los líderes, casi siempre escritos a mano, los lee y entrega las cédulas listas y las dudosas. Úsala cuando pidan leer lo nuevo, o leer, organizar o procesar planillas, listados, entregas o lotes de un líder.
---

# Leer lo que entregan los líderes

Los listados traen datos personales sensibles. No pongas nombres ni cédulas en mensajes, commits, notas ni memoria: van solo en los archivos de salida. La carpeta `Listados` va fuera del repositorio; en el computador de Gary es `C:\Users\user\Electoral\Listados`.

Desde `extractor/`, con el entorno de Python activo:

1. **Archiva lo nuevo.** `python -m extractor.entregas recibir <Listados>` mueve lo que haya en `Por leer` y lista las entregas por leer. Si entregaron otro día, agrega `--fecha 2026-12-24`: la fecha decide a quién le cuenta una cédula repetida.
   - Si llegó por el chat o quedó un archivo suelto, ponlo antes en `Por leer/<campaña>/<líder>/` (o `Por leer/<campaña>/<líder>/<sublíder>/`, con un nivel más por cada sublíder de otro sublíder; los grupos no llevan carpeta). La campaña es el cargo y el candidato: `Edil - Eva Gil`. Si no sabes para qué campaña o de quién es, pregunta; no lo adivines.
   - Lo que diga "sin una campaña ya creada" no se leyó. Si es una campaña nueva y confirman el nombre, créala con `python -m extractor.entregas campana <Listados> "<cargo> - <candidato>"`.
   - Si avisa que el mismo archivo está en dos campañas, pregunta si fue un error.
   - Si una hoja trae gente para dos candidatos que no compiten, archívala en una sola campaña. Al otro se le asigna después en la plataforma, en Documentos: no la leas dos veces.
   - Repite los pasos 2 a 5 con cada entrega. Lo que sigue pasa en su carpeta `trabajo/`. Si `lote.json` no tiene hojas, ve directo al paso 5.
   - **Si pregunta "¿Es la misma persona?", no lo decidas tú.** Alguien con un nombre parecido ya había entregado, y su listado sigue en `Por leer`. Pregúntale a Gary, con el nombre de la carpeta y el del conocido, que son de líderes y no de votantes; lee mientras tanto lo demás. Si es la misma persona, cambia el nombre de la carpeta en `Por leer` por el que ya existe, en su mismo lugar, y repite el paso. Si es otra, repítelo con `--nuevo "<nombre>"`.
   - **Si imprime `ALERTA ROJA`, avisa de inmediato, antes de seguir leyendo:** un líder, un sublíder o una cédula está en dos campañas para la misma elección. Empieza el mensaje con 🔴 y "Alerta", di cuántos son y que el detalle está en `Listados/alertas.html`. Es solo para Gary: no va en el informe de una campaña ni en nada que vea un candidato. No quites ni descuentes nada; Gary decide. También puede salir al cerrar, en el paso 5, cuando ya se conocen las cédulas.
2. **Haz la lectura 1.** Mira todas las imágenes de `lectura1/` (`h001_1.jpg` es la hoja 1, franja 1; las franjas se traslapan, no repitas renglones). Sigue `src/extractor/instrucciones_lectura.md` y escribe `trabajo/lectura1.csv`.
3. **Haz la lectura 2** igual, con `lectura2/` y `lectura2.csv`.
4. **Aclara las dudas.** `python -m extractor.lote dudas <entrega>/trabajo` lista los renglones por aclarar y los números con un largo imposible. Léelos otra vez, comparando con el resto de la hoja, y escribe solo esos en `trabajo/lectura3.csv`.
5. **Cierra la entrega.** `python -m extractor.entregas cerrar <Listados> <entrega>` crea `cedulas.csv` y `revision.csv` y actualiza el `acumulado.csv` de esa persona. Las que se leen bien pero tienen un largo imposible quedan en `mal_escritas.csv`, para la validación. Lo que ya había entregado queda en `repetidas.csv` y no se suma. También escribe `informe.html`, que explica qué pasó con cada registro. Cierra en orden de fecha, para que lo repetido quede en la entrega más nueva.
6. **Informa solo totales** por campaña y líder, desde lo que presentó hasta lo que cuenta, con el motivo de cada resta: mal escritas en el listado, hojas, personas, listas, en revisión y por qué motivos, archivos, hojas y registros repetidos y los que quedaron sin líder.

7. **Envía a la plataforma solo si lo piden.** El comando pide el usuario y la contraseña de la plataforma, así que lo corre Gary en su terminal: dale listo `python -m extractor.enviar <Listados> <entrega>`, uno por entrega y en orden de fecha, con el backend encendido. Nunca le pidas la contraseña ni la escribas tú. La campaña sale de la carpeta y la primera vez debe existir en la plataforma con el mismo nombre. Si dice que falta un líder o un sublíder, di cuántos faltan y dónde verlos en `informe.html`, y usa `--crear` solo cuando confirmen que están bien leídos. Si la plataforma dice que alguien se parece a otro, o que no encuentra un código (`L-0042`), pregúntale a Gary. No lo resuelvas usando solo el nombre.

## Las lecturas deben ser independientes

Quien hace una lectura no puede haber visto otra, ni el resultado del OCR. Si no, copia el error en vez de descubrirlo. Usa un subagente nuevo para cada lectura y dile que abra solo su carpeta de imágenes y las instrucciones. Al de la tercera dale los renglones, sin contarle qué leyeron los otros.

## Formato de cada lectura

UTF-8, separado por punto y coma, con este encabezado exacto:

```
hoja;renglon;nombre;cedula;nota;duda
```

Escríbelo con el módulo `csv` de Python, para que un punto y coma dentro de una nota no dañe las columnas.
