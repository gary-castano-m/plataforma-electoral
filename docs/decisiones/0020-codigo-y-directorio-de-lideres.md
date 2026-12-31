# 0020. Código propio y directorio de líderes

- Fecha: 2026-12-27
- Estado: propuesta (se aprueba al unir su pull request)

## Contexto

Algunos líderes con años de trabajo entregan listados, pero no dan su propia cédula. Además, quien recibe un listado puede ser un asistente que no conoce al líder. Hace falta reconocerlo para no inscribirlo dos veces.

## Decisión

- **No se exige la cédula del líder.** Cada líder o sublíder es una persona con un código que da el sistema, como `L-0042`, el mismo en todas las campañas y entregas.
- **Primero se busca en el directorio**, por cédula, luego celular y luego nombre o apodo. Si alguien de la campaña se parece, no se crea hasta confirmar que es otra persona.
- **El sistema pregunta y una persona decide.** Dos personas pueden llamarse igual, y hasta compartir un celular. Solo se unen cuando alguien lo dice, y se puede deshacer.
- **Dos cédulas distintas son dos personas.** No se pueden unir. Si una está mal escrita, primero se corrige.
- **Una persona aparece una sola vez en cada campaña.**
- **El directorio de una campaña no dice que el líder está en otra.** Eso se ve en `/api/identidades`, que es interna, igual que las alertas.
- **Cada documento puede decir quién lo recibió.**

## Alternativas

- **Exigir la cédula:** dejaría por fuera a quienes no la dan, o llevaría a inventar números.
- **Usar solo el nombre:** confunde a dos personas que se llaman igual, y no reconoce a una si la escriben distinto.

## Consecuencias

- La alerta de campañas rivales reconoce al líder por su código y compara también celular y nombres parecidos ([decisión 0017](0017-un-lider-en-dos-campanas-rivales.md)).
- Si alguien ya quedó inscrito dos veces dentro de una misma campaña, todavía no hay cómo juntar sus dos fichas.
- El nombre se compara palabra por palabra y acepta una letra distinta en las de cuatro o más: "Martha Gomes" se parece a "Marta Gómez". Por eso a veces pregunta por dos personas distintas, como Mario y María. Con más letras cambiadas ("Jhon" y "John") no lo detecta, salvo por el celular o la cédula.
- `recibidoPor` es un nombre escrito a mano. Con inicio de sesión lo pondrá el sistema, y el asistente no podrá abrir las rutas internas. *(Hecho en la [decisión 0023](0023-usuarios-y-permisos-por-campana.md).)*
