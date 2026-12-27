# 0015. Cómo pasan a la campaña los registros que se leen de un documento

- Fecha: 2026-12-27
- Estado: propuesta (se aprueba al unir su pull request)

## Contexto

Los documentos ya se pueden subir ([decisión 0013](0013-documentos-que-se-suben.md)) y el extractor ya separa lo que leyó en listo, dudoso y mal escrito (decisiones [0007](0007-claude-lee-los-manuscritos.md) y [0011](0011-cedulas-mal-escritas.md)). Falta el puente entre los dos.

## Decisión

- **Se entrega por documento, en JSON y no como CSV.** Así cada registro queda amarrado al archivo del que salió, y la fecha y el líder los pone la ficha del documento.
- **Lo listo entra confirmado, aunque venga de una foto.** Ya pasó por dos lecturas que coincidieron. Una foto registrada a mano, sin esa comprobación, sigue entrando por revisar.
- **El backend no confía a ciegas:** vuelve a mirar la forma del número. Lo que no la cumpla va a revisión.
- **Una cédula mal escrita se guarda tal como está,** en un estado propio. No cuenta, se explica con su defecto ("tiene 9 dígitos") y se puede corregir. Quien revisa una duda también puede concluir que el número está escrito así.
- **Las repetidas no se marcan al importar.** El backend las calcula al consultar, con la misma regla para todo. La excepción es un renglón repetido sin cédula, porque hubo dudas las dos veces: ahí no hay con qué comparar, así que confía en lo que dijo el extractor y lo guarda descartado.
- **Los sublíderes de las hojas se buscan por su nombre,** sin contar tildes ni mayúsculas, entre la gente del líder que entregó. Los que no existen solo se crean si se pide.
- **Un documento se lee una vez.** Si se subió por error y ya se leyó, al retirarlo sus registros quedan descartados, con el motivo.

## Consecuencias

- Si un dígito se lee mal las dos veces y el resultado tiene forma de cédula, entra confirmado. La Registraduría ayuda a descubrirlo, comparando el puesto. En la muestra medida no pasó, pero es pequeña (23 cédulas).
- Un PDF se anota con origen `FOTO`, porque casi siempre es una hoja escaneada.
- Falta el programa que manda al backend lo que hoy el extractor deja en archivos CSV.
