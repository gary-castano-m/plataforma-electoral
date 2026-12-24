# Planilla

La hoja que se le ofrece al líder que todavía no tiene su listado. **No es obligatoria:** quien ya tiene sus registros en Word, Excel, foto o cuaderno los entrega como están ([decisión 0004](../docs/decisiones/0004-planilla-propia-no-exclusiva.md)).

## El concepto

### Una casilla por número

Si alguien escribe `1047` de corrido, el lector debe decidir primero dónde termina un número y empieza el otro, y después cuál es cada uno. Con casillas, lo primero ya viene resuelto. Además se nota si falta un dígito: `104738291` parece una cédula normal, pero en la planilla deja vacía la última casilla.

### Por qué está dibujada así

| En la hoja | Para qué |
|---|---|
| 10 casillas | El NUIP tiene [10 dígitos](https://cancilleria.gov.co/sites/default/files/Normograma/docs/resolucion_registraduria_3571_2003.htm). Las cédulas anteriores son más cortas y dejan casillas vacías al final |
| Bordes celestes | El computador puede borrar el celeste y dejar solo el bolígrafo. En negro, un borde se confunde con un 1 |
| Cuadros negros en las esquinas | Cada uno es distinto. Con ellos se endereza la foto y se reconoce que la hoja es nuestra |
| Celular y puesto dicen «opcional» | Con nombre y cédula el registro ya sirve. Un espacio vacío no es un error ni manda el renglón a revisión |
| Firma en cada renglón | Aparecer en el listado revela afinidad política, un dato sensible: la ley pide autorización explícita de cada persona |

### Qué pasa si falta un campo

| Falta | Qué se hace |
|---|---|
| Celular o puesto | Nada. El puesto lo da después la Registraduría |
| Firma | El registro se acepta, pero en la hoja no queda la autorización de esa persona y hay que obtenerla de otra forma |
| Nombre o cédula | Va a revisión: sin eso no se sabe de quién es el apoyo |

Frente a la versión del Anexo F del proyecto de investigación, conserva los 15 registros por hoja, quita el barrio y sube el ancho por dígito de unos 5,5 mm a 7,6 mm.

### Lo que falta saber

En fotos simuladas (torcida, al revés, de baja resolución y fotocopiada en gris) se ubicaron bien las 150 casillas y se distinguieron las llenas de las vacías. Cuando una esquina quedó por fuera de la foto, faltó una marca y la hoja no se pudo ubicar. Eso prueba que las casillas **se encuentran**, no que los números **se lean mejor**. Para eso está la prueba con letra de verdad.

## La práctica

| Archivo en `imprimibles/` | Uso |
|---|---|
| `planilla-de-apoyos.pdf` | La hoja para imprimir, en tamaño carta horizontal |
| `prueba-de-lectura.pdf` | 15 registros inventados y una planilla marcada como prueba |
| `medidas.json` | Dónde está cada columna y cada casilla, en milímetros, para el programa que recorta la foto |

Para cambiar el diseño se edita `generar.py` y se vuelve a generar:

```powershell
pip install -r requirements.txt
python generar.py
pytest
```

Si una medida cambia después de haber impreso hojas, hay que subir `VERSION` y usar otros números de marca: las hojas viejas seguirán circulando y el programa debe poder distinguirlas.

Antes de usarla con personas reales, un abogado debe revisar el texto de la autorización.
