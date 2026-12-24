---
name: leer-listados
description: Lee el lote de listados de un líder, casi siempre escritos a mano, y entrega las cédulas listas y las dudosas. Úsala cuando pidan leer, extraer o procesar planillas, listados o lotes de un líder.
---

# Leer el lote de un líder

Los listados traen datos personales sensibles. No pongas nombres ni cédulas en mensajes, commits, notas ni memoria: van solo en los archivos de salida. Trabaja en carpetas que Git ignora (`entrada/`, `salida/`) o fuera del repositorio.

Desde `extractor/`, con el entorno de Python activo:

1. **Prepara el lote.** `python -m extractor.lote preparar "entrada/<líder>" "salida/lotes/<líder>"`. Los archivos digitales quedan resueltos aquí. Si no hay hojas para leer, pasa al paso 5.
2. **Haz la lectura 1.** Mira todas las imágenes de `lectura1/` (`h001_1.jpg` es la hoja 1, franja 1; las franjas se traslapan, no repitas renglones). Sigue `src/extractor/instrucciones_lectura.md` y escribe `lectura1.csv` en la carpeta del lote.
3. **Haz la lectura 2** igual, con `lectura2/` y `lectura2.csv`.
4. **Aclara las dudas.** `python -m extractor.lote dudas <lote>` lista los renglones por aclarar. Léelos otra vez, comparando con el resto de la hoja, y escribe solo esos en `lectura3.csv`.
5. **Cruza.** `python -m extractor.lote cruzar <lote> salida` crea `cedulas.csv` y `revision.csv`.
6. **Informa solo totales:** hojas, personas, listas, en revisión y por qué motivos.

## Las lecturas deben ser independientes

Quien hace una lectura no puede haber visto otra, ni el resultado del OCR. Si no, copia el error en vez de descubrirlo. Usa un subagente nuevo para cada lectura y dile que abra solo su carpeta de imágenes y las instrucciones. Al de la tercera dale los renglones, sin contarle qué leyeron los otros.

## Formato de cada lectura

UTF-8, separado por punto y coma, con este encabezado exacto:

```
hoja;renglon;nombre;cedula;nota;duda
```

Escríbelo con el módulo `csv` de Python, para que un punto y coma dentro de una nota no dañe las columnas.
