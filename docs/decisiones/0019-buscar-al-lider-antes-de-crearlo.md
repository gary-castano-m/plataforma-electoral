# 0019. Se busca al líder entre los conocidos antes de crearlo

- Fecha: 2026-12-27
- Estado: propuesta (se aprueba al unir su pull request)

## Contexto

Un líder entrega hoy, y un mes después trae otro listado que recibe un asistente que no lo conoce. Si el asistente escribe el nombre de otra forma, el sistema lo toma como alguien nuevo: sus repetidas no se detectan y su acumulado queda partido en dos.

## Decisión

- Lo primero al recibir es buscar entre los líderes y sublíderes que ya entregaron, en todas las campañas y todos los niveles.
- Si el nombre se parece a uno conocido, el listado se queda en `Por leer` y se pregunta. No se unen solos, porque dos personas pueden tener nombres parecidos.
- También se pregunta si el mismo nombre ya está en otro lugar de la campaña. Pedro puede llegar como líder cuando ya era sublíder de Marta.
- La carpeta puede llevar al final el código de la plataforma, `Marta Gómez L-0042`. Dos códigos distintos son dos personas, aunque se llamen igual. El extractor no crea códigos.
- Si al enviar no aparece ese código, se detiene y se pregunta. No se usa el nombre en su lugar.
- El mismo nombre exacto en otra campaña no se pregunta. Si las campañas compiten, sale la alerta roja ([decisión 0018](0018-listados-por-campana.md)).

## Consecuencias

- Aquí solo se compara el nombre, porque la carpeta no trae cédula ni teléfono. Buscar primero por esos datos es del directorio de la plataforma.
- Dos personas con el mismo nombre exacto y el mismo líder caen en la misma carpeta. Se distinguen con el código o el segundo apellido.
- A veces preguntará por dos personas distintas. Es preferible a duplicar a una.
