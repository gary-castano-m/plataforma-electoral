# 0008. Las entregas se archivan por líder, sublíder y fecha

- Fecha: 2026-12-24
- Estado: aceptada. La [0018](0018-listados-por-campana.md) agrega la campaña antes del líder

## Contexto

Los líderes no entregan todo de una vez: hoy unos registros, mañana otros y en un mes muchos más. Además, una cédula repetida le cuenta al primero que la entregó, así que hay que poder demostrar quién llegó primero.

## Decisión

- Los archivos entran por una sola carpeta, `Por leer`, con el nombre del líder. Los que llegan por el chat se ponen ahí mismo.
- El programa los mueve a `líder/sublíder/fecha`. Primero la persona y después la fecha, porque la pregunta de siempre es "¿qué ha entregado Marta?".
- La fecha es la del día en que se archiva, salvo que se indique otra.
- Cada entrega queda aparte con sus originales. Nada se borra ni se pisa.
- Un archivo idéntico que ya entregó esa misma persona se guarda, pero no se lee otra vez. Si lo entrega otro líder, sí se lee.
- La carpeta decide el líder. Si la hoja trae otro nombre en la casilla del líder, queda como sublíder. Si solo falta o sobra un apellido (Marta Gómez y Marta Gómez Díaz), se toma como la misma persona.

## Consecuencias

- El acumulado de cada persona se puede volver a calcular desde sus entregas.
- Las repetidas entre líderes distintos no se resuelven aquí: ese es el semáforo de la plataforma, que usará estas fechas.
- El archivo vive en un solo computador, con datos sensibles. Hace falta una copia de seguridad cifrada.
- En la plataforma final los documentos se subirán por la web ([decisión 0005](0005-carga-de-documentos.md)) con la misma organización.
