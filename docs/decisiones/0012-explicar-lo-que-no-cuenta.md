# 0012. El sistema explica por qué no cuenta cada registro

- Fecha: 2026-12-24
- Estado: propuesta (se aprueba al unir su pull request)

## Contexto

Un líder dice que entregó 225 personas y el sistema le cuenta 195. Si no se explica la diferencia, parece un error o una injusticia. La regla del proyecto es que siempre se diga qué pasó con cada registro.

## Decisión

- Cada apoyo guarda su **fecha de entrega** y, si viene de un documento, el archivo, la hoja y el renglón.
- El backend arma la explicación: lo entregado, cada resta con su cantidad y su motivo, y lo que cuenta. La web, la app y los reportes muestran la misma, sin volver a calcularla.
- Una hoja repetida se reconoce con el criterio de la [decisión 0009](0009-hojas-y-registros-repetidos.md).
- "El primero que la entregó" se decide con la fecha de entrega. Si dos líderes entregan el mismo día, cuenta para el que se registró primero.
- Para descartar un registro hay que escribir el motivo.

## Consecuencias

- Si se registra tarde una entrega vieja, un apoyo que ya le contaba a un líder puede pasar a contarle a otro. Es lo justo, pero puede sorprender: por eso se dice quién lo entregó antes.
- La fecha de entrega decide a quién le cuenta alguien, así que cambiarla es delicado. Cuando haya usuarios, debe quedar quién la escribió.
- Lo registrado antes de este cambio se toma como entregado el día en que se registró.
