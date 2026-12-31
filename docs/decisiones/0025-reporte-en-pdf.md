# 0025. Reporte en PDF con los totales por líder

- Fecha: 2026-12-31
- Estado: propuesta (se aprueba al unir su pull request)

## Contexto

Eva, la candidata, ve en pantalla que le cuentan 239 de 396. En la reunión con sus líderes necesita llevar esa cuenta en la mano, y que cada uno entienda la suya. Si Julio dice "yo entregué 29, ¿por qué me cuentan 16?", el papel tiene que responder: 6 ya los había traído Juan, 4 votan en otra parte, 2 no están en el censo y 1 tiene la cédula mal escrita.

## Decisión

**Un PDF con tres partes:** la cuenta general, una tabla con lo que entregó y le cuenta a cada líder, y por qué se le restó a cada uno.

- **Sale de lo que está elegido en Resultados:** la campaña, un grupo, un líder solo o un líder con su gente.
- **Usa las mismas cuentas de la pantalla.** Si las hiciera aparte, algún día dirían números distintos. Todas las consultas ven la base en el mismo instante, así que los líderes siempre suman el total.
- **Muestra aparte la calidad y el aprovechamiento** ([decisión 0024](0024-calidad-y-aprovechamiento.md)), del total y de cada líder. Con solo "cuentan 10 de 40", Rita parecería mala líder, y su calidad es 97,5 %.
- **Lleva la fecha y la hora.** Mañana pueden llegar más listados, y sin eso nadie sabría cuál papel es el vigente. Hasta el 30 de septiembre de 2027 avisa que lo consultado es provisional.
- **No lleva nombres ni cédulas de los votantes.** Un PDF se reenvía por WhatsApp y nadie sabe a dónde llega. Quien necesite ver los registros los mira en la plataforma, con su usuario.
- **No dice quién está "Por reevaluar".** Es una opinión que el candidato no ve ([decisión 0024](0024-calidad-y-aprovechamiento.md)).
- **Se hace en el backend, con OpenPDF.** Funciona sin internet, y un reporte sale igual desde cualquier navegador. La versión 3 es la última que sirve con Java 21.
- **Queda anotado quién lo sacó y cuándo.**

## Alternativas

- **Imprimir la página desde el navegador:** no hay que programar nada, pero Flutter dibuja la pantalla como una imagen y al imprimir se corta.
- **Hacer el PDF en la web:** le tocaría repetir las reglas que hoy solo tiene el backend.
- **Excel:** sirve para volver a calcular, pero cualquiera puede cambiar un número y reenviarlo como si fuera nuestro.
- **Guardar cada reporte:** permitiría comparar con el del mes pasado. Por ahora se hace en el momento y no se guarda.

## Consecuencias

- El PDF es una foto: no cambia aunque la plataforma cambie.
- Trae los nombres de los líderes, los de sus archivos y los motivos de descarte tal como se escribieron. No conviene poner ahí el nombre de un votante.
- El candidato y sus asistentes pueden reenviarlo a quien quieran.
