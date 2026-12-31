# 0024. Calidad y aprovechamiento de lo que entrega un líder

- Fecha: 2026-12-31
- Estado: aceptada. El aprovechamiento cambió en la [decisión 0027](0027-aprovechamiento-real.md): ahora es sobre todo lo entregado.

## Contexto

Rita trae en una sola hoja gente de los pueblos, para el candidato a la gobernación, y gente de Cartagena, para el del concejo. Los dos candidatos son afines. En la campaña del concejo le cuentan 10 de 40, un 25 %, y parece mala líder. No lo es: 39 de sus 40 registros están bien. Omar entrega 40 y le cuentan 20, un 50 %, y parece el doble de bueno. Pero la mitad de sus cédulas no existe en el censo.

Un solo porcentaje mezcla dos preguntas: si el líder trabaja bien y si su gente le sirve a esta campaña.

## Decisión

**Dos medidas separadas.**

| | Pregunta | Cómo se calcula | Rita | Omar |
|---|---|---|---|---|
| Calidad | ¿Los registros están bien, voten donde voten? | Los que aparecen en el censo, entre los consultados y los mal escritos | 97,5 % | 50 % |
| Aprovechamiento | De los que están bien, ¿cuántos votan donde esta campaña los necesita? | Los que votan en el territorio, entre los que aparecen en el censo | 25,6 % | 100 % |

- **No baja la calidad lo que no es culpa del líder o no se sabe:** los que votan en otra parte, los repetidos con otro líder, los que él mismo entregó dos veces, los que faltan por revisar y los descartados.
- **Mientras falten consultas, la calidad es una estimación.** Supone que los que faltan saldrán como los ya consultados, y lo dice. Los mal escritos se conocen desde el primer día: sin esa corrección pesarían de más.
- **Por zona se muestran cantidades, no porcentajes.** Un registro fuera del censo no tiene municipio ni puesto. Un porcentaje por zona siempre saldría alto y escondería justo las fallas.
- **"Por reevaluar" sale solo por calidad baja**, con lo que cada quien entregó directamente: menos de 70 % y al menos 30 registros ya consultados. Con 3 consultados, un solo error ya sería 67 %. Trae el motivo y si mejoró en la última entrega. No quita registros ni cambia nada: decide una persona. Los dos números están en `application.yaml`.
- **"Por reevaluar" lo ven el administrador y sus asistentes.** Es una opinión sobre una persona. No la ven el candidato ni sus asistentes, y al presentar la pantalla ni siquiera se pide. La calidad y el aprovechamiento sí los ve toda la campaña.

**Un listado se sube una vez y se asigna a varias campañas.** Lo hace el administrador, o un asistente administrativo que tenga las dos.

- Cada campaña recibe su copia: su documento, su líder y sus registros. Así cada una descuenta según su territorio, y nada en una dice que el listado también está en otra.
- No se puede si las campañas compiten, o si a alguna le falta el cargo.
- Hay que confirmar que esas personas también autorizaron al otro candidato.
- Lo que respondió la Registraduría se comparte entre las copias: el captcha se resuelve una vez.
- Revisar o corregir un registro vale en las dos, porque es la misma hoja. Descartar o retirar vale solo en la campaña donde se hace.
- Si en la otra campaña hay un líder parecido, pregunta antes de inscribirlo.

## Alternativas

- **Un porcentaje de efectividad por zona:** era la idea inicial. Se cambió por cantidades, por lo que se explica arriba.
- **Partir el listado por zona antes de subirlo:** habría que saber dónde vota cada quien antes de consultarlo.
- **Un solo registro compartido entre campañas:** menos datos, pero un descuido en una consulta revelaría la otra campaña, y descartar en una borraría en las dos.
- **Contar los repetidos con otro líder como falla:** dos líderes del mismo barrio conocen a la misma gente. Se informan, sin bajar la calidad.

## Consecuencias

- Un dígito mal leído por nosotros también queda fuera del censo y le baja la calidad al líder. Por eso el motivo pide comparar con la hoja antes de decidir.
- Los mal escritos bajan la calidad, pero no cuentan para llegar a los 30 consultados. Quien solo tenga mal escritos no sale por reevaluar.
- Si la hoja o el nombre del archivo mencionan a un candidato, la otra campaña lo va a ver: la plataforma lo advierte, pero no lo puede revisar sola.
- Al corregir un registro que está en dos campañas, la actividad queda anotada solo en la campaña desde donde se corrigió.
- Que las personas autorizaron a los dos candidatos lo afirma quien asigna. La plataforma no guarda la prueba.
