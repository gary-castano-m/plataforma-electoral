# 0017. Alerta cuando un líder entrega a dos campañas para la misma elección

- Fecha: 2026-12-27
- Estado: propuesta (se aprueba al unir su pull request)

## Contexto

La plataforma se le puede ofrecer a varios candidatos, incluso a dos que compiten por el mismo puesto. Gary pidió una alerta en rojo cuando un líder o sublíder tenga registros en ambas campañas: no es lógico que apoye a dos candidatos para la misma elección.

## Decisión

- **Misma elección** es el mismo cargo en el mismo territorio. Dos alcaldías de Cartagena compiten; una alcaldía y una gobernación no, ni dos ediles de localidades distintas. Una campaña cerrada ya no compite.
- **La cédula del líder dice si es la misma persona.** Es opcional. Si está en las dos campañas y es igual, la alerta es `SEGURA`; si son distintas, no hay alerta aunque se llamen igual. Si falta alguna y coincide el nombre, es `POSIBLE`.
- **Hace falta que haya entregado** al menos un registro sin descartar en cada una. Estar anotado como líder no basta.
- **No cambia las cuentas.** Es un aviso sobre el líder, distinto del rojo de una cédula repetida. Una persona decide qué hacer.
- **Es interna.** Va en `/api/alertas`, fuera de las rutas de cada campaña, porque mostrársela a un candidato le revelaría datos de su rival.

## Consecuencias

- Hoy no hay inicio de sesión, así que quien abra la API en el computador puede verla. Cuando haya usuarios, la ruta debe quedar solo para quien administra.
- Una campaña sin cargo ni territorio no se puede comparar y no genera alertas.
- Si el nombre está escrito distinto y falta la cédula, no se detecta.
