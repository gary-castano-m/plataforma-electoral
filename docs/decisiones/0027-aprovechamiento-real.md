# 0027. Un solo porcentaje para mirar: el aprovechamiento real

- Fecha: 2026-12-31
- Estado: propuesta (se aprueba al unir su pull request)
- Cambia el aprovechamiento de la [decisión 0024](0024-calidad-y-aprovechamiento.md). La calidad y lo demás siguen igual.

## Contexto

Marta entrega 100 registros. Ya se consultaron todos: 60 votan en la localidad de la campaña, 25 votan en otra parte y 15 están mal. La pantalla mostraba tres porcentajes: "cuentan 60 %", "calidad 85 %" y "aprovechamiento 70,6 %". El último era 60 de los 85 que aparecen en el censo, y nadie lo leía así. Quien ve "aprovechamiento 70,6 %" entiende que a la campaña le sirven 70 de los 100, y son 60.

## Decisión

**Aprovechamiento real: de todo lo que entregó, cuántos pueden votar por esta campaña.** El de Marta es 60 de 100, 60 %. Reemplaza al anterior, para no dejar dos con nombres parecidos.

| | Entregó | Sirven | Otra zona | Mal | Aprovechamiento real | Calidad |
|---|---|---|---|---|---|---|
| Marta | 100 | 60 | 25 | 15 | 60 % | 85 % |
| Pedro | 100 | 60 | 5 | 35 | 60 % | 65 % |

A la campaña los dos le sirven igual. La calidad queda aparte y más pequeña, porque responde otra cosa: a Marta le falla poco y a Pedro mucho.

- **Es lo primero que se ve**, grande y en un recuadro oscuro, en la pantalla y en todos los reportes en PDF. En la lista de líderes y en la tabla del reporte va junto a los números de donde sale, "15 de 40", y aparte los que faltan por comprobar. Al principio salía junto a los que cuentan, 35, y la división no cuadraba.
- **No va en amarillo ni en ningún color del semáforo.** Amarillo ya significa repetido. Lo resaltan el tamaño y el recuadro.
- **Lo demás va en cantidades.** Por qué no cuentan los otros 40 se dice con números: 25 en otra parte, 10 fuera del censo, 5 mal escritos. Un porcentaje en cada renglón le quitaba fuerza al que importa. Los motivos en cero no salen.
- **Mientras falte gente por comprobar dice "por ahora"** y hasta dónde puede llegar. Solo entra lo comprobado: si Nora entregó 40, ya se sabe que 15 sirven y faltan 20, sale "37,5 %, por ahora: puede subir hasta 87,5 %".
- **Si no se ha consultado nada, dice "Aún no se sabe"** en lugar de 0 %.

## Alternativas

- **Dividir los que cuentan, incluidos los que faltan por consultar:** Nora empezaría en 87,5 % y bajaría con cada consulta. Prometería votos que nadie ha comprobado.
- **Dejar los dos aprovechamientos:** nombres casi iguales con números distintos.
- **Quitar la calidad:** Marta y Pedro se verían idénticos.

## Consecuencias

- Los que falta comprobar son tres casos: no se han consultado, su puesto no tiene localidad, o un dígito está por revisar. Una campaña sin cargo no sabe cuál es su territorio, así que se queda en "aún no se sabe".
- "Cuentan" sigue incluyendo los que faltan por consultar, como siempre. A medias es mayor que los que ya se sabe que sirven, y por eso dice "Cuentan, con 20 por comprobar".
- La cuenta está en `Totales`, en el backend para los reportes y en la web para la pantalla. Si cambia en un lado, hay que cambiarla en el otro.
