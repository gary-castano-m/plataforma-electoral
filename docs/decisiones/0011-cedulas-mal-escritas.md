# 0011. Una cédula mal escrita no es una duda de lectura

- Fecha: 2026-12-24
- Estado: aceptada

## Contexto

Las cédulas colombianas suelen tener hasta 8 dígitos, o 10 que empiezan por 1. Cuando aparece una de 9 puede ser que la leímos mal o que la escribieron así. Antes las dos iban a revisión, pero mirar la hoja solo sirve en el primer caso.

## Decisión

- **Duda de lectura:** algo no se distingue o las lecturas no coinciden. Va a `revision.csv` y se resuelve mirando la hoja, antes de validar. Si no, el reporte culparía al líder de un error nuestro.
- **Mal escrita:** todas las lecturas vieron el mismo número, sin dudas, y ese número no puede ser una cédula. Va a `mal_escritas.csv` tal como está escrita. No se corrige, no se adivina y no se le pregunta al líder antes.
- Los números con un largo imposible siempre pasan por la tercera lectura, para descartar que el error sea nuestro.
- Las mal escritas pasan a la validación de la Registraduría y salen explicadas en el reporte final. Mientras tanto no cuentan.

## Consecuencias

- La validación no descubre todos los errores. Si cambiaron un dígito y quedó la cédula de otra persona, el número existe. Ayuda comparar el puesto que escribió el líder con el que devuelva la consulta.
- "No se encontró en el censo" no significa siempre que esté mal escrita: puede ser una cédula real que no está habilitada para votar. El reporte debe decir lo primero.
