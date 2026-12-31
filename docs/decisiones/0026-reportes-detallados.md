# 0026. Reportes detallados

- Fecha: 2026-12-31
- Estado: propuesta (se aprueba al unir su pull request)

## Contexto

El reporte resumido ([decisión 0025](0025-reporte-en-pdf.md)) le dice a Rita que 29 de sus 40 votan en otra parte. Rita pregunta: "¿cuáles 29?". Para responderle hay que mostrarle cada cédula, con el municipio donde vota y el renglón de su hoja.

Gary necesita además lo contrario: partir de cualquier punto del árbol y bajar hasta el último sublíder y cada cédula. Pero una campaña de 50.000 registros, uno por uno, son más de 2.000 hojas.

Y hay algo que lo simplifica: un líder solo pregunta por lo que no le contó. De los buenos le basta saber cuántos son y dónde votan.

## Decisión

Son dos PDF, porque los lee gente distinta. Los dos muestran lo mismo de cada persona:

- **Los que no cuentan, uno por uno,** en una tabla por cada motivo: cédula, nombre, qué pasó y dónde está en la hoja.
- **Los pendientes de revisar, aparte.** También uno por uno, pero el papel aclara que todavía no cuentan, no que estén mal.
- **Los que cuentan, por puesto de votación, con su cantidad.** Si todavía no se han consultado en la Registraduría, van en un renglón "Puesto sin consultar". Así la tabla siempre suma el total de los que cuentan.

### El que se le muestra a un líder

**De un líder a la vez.** Empieza con la misma cuenta del resumido y sigue con el detalle.

- **Dice la calidad y el aprovechamiento junto a la cuenta.** A Rita le cuentan 10 de 40, pero 39 están bien: su gente vota en los pueblos. El papel lo aclara para que nadie la juzgue por el 25 %. No dice quién está "Por reevaluar".
- **No nombra a los otros líderes.** El papel se le muestra a uno de ellos. Si alguien se repite dice "Otro líder la había entregado antes", y no cuál.
- **Solo trae lo que entregó directamente.** Cada sublíder tiene el suyo: así a nadie se le muestra la gente de otro.

### El detallado con filtros, de uso interno

Sale de la campaña, un grupo o un líder con su gente. Trae la tabla del árbol completo y, debajo, a cada persona marcada con sus subtotales y su detalle.

- **Se marcan las ramas que se detallan.** Las demás salen en una línea de resumen. Marcar a alguien marca a su gente, y adentro se puede quitar una rama. Al empezar no hay nada marcado.
- **También se puede pedir todo uno por uno, o un solo resultado,** por ejemplo los que votan en otra parte. Es la forma de llegar hasta cada cédula, también las que cuentan.
- **Los totales nunca cambian con los filtros.** Si cambiaran, dos papeles de la misma campaña dirían números distintos. El papel dice arriba qué se escogió y cuántos registros trae.
- **Aquí sí se dice a qué líder le cuenta un repetido**, y por eso el papel advierte que no se le muestre a ninguno.

### Los dos

- **Los sacan el administrador y sus asistentes administrativos.** Al candidato y a los suyos les queda el resumido. Llevan los datos de cientos de personas, y un PDF se reenvía fácil.
- **Desaparecen al presentar la pantalla**, porque el candidato está mirando.
- **Advierten en cada hoja que llevan nombres y cédulas**, porque las hojas se separan.
- **Queda anotado quién los sacó, cuándo y de quién.**

## Alternativas

- **Agregar las cédulas al resumido:** ese se entrega al candidato y a sus líderes, y pasaría a llevar los datos de todos.
- **Tapar parte de la cédula:** protege más, pero el líder no podría buscarla en su hoja.
- **Todo uno por uno, siempre:** nadie pregunta por los buenos, y ocupaban la mayoría de las hojas.

## Consecuencias

- Las ramas escogidas viajan en la dirección. Si son cientos sueltas, la dirección crece: por eso el backend acepta hasta 64 KB.
- La advertencia no impide que alguien lo reenvíe. Conviene mostrarlo o entregarlo impreso, y borrar el archivo después.
- Los nombres de los archivos y los motivos de descarte salen como se escribieron. Si mencionan a otro líder o a otra campaña, el líder lo va a leer.
