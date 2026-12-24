# 0004. Planilla propia, pero no exclusiva

Fecha: 2026-12-24

## Contexto
Una planilla con una casilla por dígito ayuda a leer la cédula. Pero muchos líderes ya tienen sus registros y no van a pasarlos a otro formato, sobre todo porque es más trabajo. Si la plataforma lo exigiera, se perderían esos apoyos.

## Decisión
Hay dos entradas y un solo resultado:

```
foto con las 4 marcas  -> se recorta casilla por casilla -+
                                                          +-> mismas reglas -> mismo CSV
cualquier otro archivo -> lector general                 -+
```

- La planilla se **ofrece** a quien empieza de cero o necesita más hojas. Nunca es requisito.
- Nadie tiene que avisar qué formato usó: lo dicen las marcas de las esquinas.
- Si a una planilla no se le ven las marcas, sigue por el lector general. No se rechaza.
- Lo indispensable es nombre y cédula. Celular, puesto y firma se guardan si vienen, y si faltan el registro sirve igual.
- Las reglas sobre qué es una cédula son las mismas para las dos entradas.

## Consecuencias
- El lector general sigue siendo lo principal, porque por ahí entrará buena parte de los listados.
- El recorte por casillas solo se construye si la prueba con letra real muestra que se lee mejor.
- **La autorización queda pendiente cuando no hay firma**, sea en un listado propio del líder o en un renglón de la planilla sin firmar. La ley exige autorización previa y explícita para datos sensibles ([Ley 1581 de 2012](https://www.funcionpublica.gov.co/eva/gestornormativo/norma.php?i=49981), artículos 5, 6 y 9) y la SIC lo reiteró para fines electorales en la [Circular Externa 002 de 2026](https://sedeelectronica.sic.gov.co/sites/default/files/normativa/Circular%20externa%20002%20de%202026.pdf). Hay que definir con un abogado cómo se consigue sin que el líder repita su listado.
