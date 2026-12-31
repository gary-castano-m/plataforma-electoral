# 0017. Alerta cuando dos campañas rivales comparten un líder o a su gente

- Fecha: 2026-12-27
- Estado: propuesta (se aprueba al unir su pull request)

## Contexto

La plataforma se le puede ofrecer a varios candidatos, incluso a dos que compiten por el mismo puesto. Gary pidió una alerta roja inmediata cuando un líder o sublíder esté en ambas campañas: no es lógico que apoye a dos candidatos para la misma elección. Él decide qué hacer con cada caso.

## Decisión

- **Misma elección** es el mismo cargo en el mismo territorio. Dos alcaldías de Cartagena compiten; una alcaldía y una gobernación no, ni dos ediles de localidades distintas. Una campaña cerrada ya no compite.
- **Es inmediata.** Se calcula al consultar, así que existe desde que se registra al líder en la segunda campaña, sin esperar la validación.
- **Si una campaña no dice a qué cargo aspira, también avisa,** y dice qué falta. Puede que no compitan, pero callarlo sería peor. Al anotar el cargo, la alerta se confirma o desaparece sola.
- **Los registros de un líder incluyen los de sus sublíderes,** porque muchos no entregan nada a su propio nombre.
- **Hay tres tipos**, del más grave al menos grave:
  - `MISMO_LIDER`: tiene la misma cédula en las dos.
  - `POSIBLE_MISMO_LIDER`: se llama igual y a alguno le falta la cédula. Con cédulas distintas son dos personas.
  - `PERSONAS_EN_COMUN`: son dos líderes distintos, pero entregaron a la misma gente. Solo se comparan cédulas confirmadas.
- **Sigue a la vista hasta que se marca como atendida**, con una nota opcional. Vuelve a salir si empeora: si un "posible" se confirma o si aparecen más personas en común.
- **No cambia las cuentas.** Es un aviso distinto del rojo de una cédula repetida.
- **Es interna.** Va en `/api/alertas`, fuera de las rutas de cada campaña, porque mostrársela a un candidato le revelaría datos de su rival.

## Consecuencias

- Hoy no hay inicio de sesión, así que quien abra la API en el computador puede verla. Cuando haya usuarios, la ruta debe quedar solo para quien administra. *(Hecho en la [decisión 0023](0023-usuarios-y-permisos-por-campana.md).)*
- Si el nombre está escrito distinto y falta la cédula, el líder no se detecta por su nombre; sí por la gente en común.
