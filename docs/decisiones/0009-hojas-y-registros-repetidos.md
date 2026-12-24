# 0009. Una hoja repetida se reconoce por sus personas, no por el archivo

- Fecha: 2026-12-24
- Estado: propuesta

## Contexto

Un líder entrega 10 hojas el lunes y 5 el martes, y dos de las del martes ya venían el lunes. Si les tomó otra foto, el archivo es distinto y compararlo no sirve. También puede repetirse un solo registro. En ningún caso se puede sumar dos veces.

## Decisión

Al cerrar una entrega se compara con todo lo que esa persona ya había entregado, y con el resto de la misma entrega:

- **Hoja repetida:** al menos 3 cédulas, y el 80 % de las que se leyeron, ya estaban juntas en una misma hoja. No se exige el 100 % porque un dígito puede leerse distinto o pudieron agregar personas.
- **Registro repetido:** la misma cédula con un nombre parecido, en una hoja que sí es nueva. Si antes la entregó otro sublíder, se dice, porque eso le importa al semáforo.
- **Lo repetido no se borra:** queda en `repetidas.csv`, con la entrega, el archivo y el renglón donde ya estaba.
- **Lo agregado a una hoja repetida sí cuenta,** porque es gente nueva.
- **Las contradicciones van a revisión:** la misma hoja leída con otro número, o la misma cédula con otro nombre.

## Consecuencias

- La hoja repetida se lee antes de saber que lo es. Ese gasto da una comprobación gratis: si las dos lecturas no coinciden, hay un error que de otro modo nadie vería.
- Una hoja con menos de 3 cédulas legibles no se reconoce como repetida, pero sus registros sí, uno por uno.
- Los umbrales (3 y 80 %) son un punto de partida y se ajustan con casos reales.
- Entre líderes distintos decide el semáforo de la plataforma.
