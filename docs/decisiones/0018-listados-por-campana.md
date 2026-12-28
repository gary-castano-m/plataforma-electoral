# 0018. Los listados se separan por campaña

- Fecha: 2026-12-27
- Estado: propuesta (se aprueba al unir su pull request)

## Contexto

Un mismo líder puede entregar un listado para un candidato a edil y otro para uno a gobernación. El archivo de entregas ([decisión 0008](0008-archivo-de-entregas.md)) solo guardaba el líder y la fecha: los dos listados quedaban juntos, y quien apareciera en ambos salía como repetido.

## Decisión

- La campaña es la primera carpeta, con cargo y candidato: `Por leer/Edil - Eva Gil/Marta Gómez/`. No va por líder, porque cada candidato debe ver solo lo suyo.
- Lo repetido se busca solo dentro de una campaña. La misma persona puede apoyar a un edil y a un gobernador.
- Cada campaña se crea una vez, a propósito. Un nombre mal escrito no abre otra.
- Lo que llega sin una campaña creada se queda en `Por leer` y se pregunta para quién es.
- El mismo archivo en dos campañas se lee en las dos, pero se avisa, porque puede ser un error.
- Un líder, un sublíder o una cédula en dos campañas para el mismo cargo da una alerta roja en `Listados/alertas.html`, solo para quien administra. Es la misma idea de la decisión 0017 de la plataforma. No descuenta registros ni aparece en los informes.
- Cada campaña lleva su propio `entregas.csv`.
- Al enviar a la plataforma, la campaña sale de la carpeta y no se escribe a mano. En el primer envío se busca por su nombre; después, por su identificador, que queda en `campana.json`. El nombre cambia al editar la ficha del candidato y el identificador no.
- `Demostración` es la única campaña sin cargo. Se usa para mostrar la plataforma y cambiar la ficha en vivo, y no participa en la alerta.

## Consecuencias

- En la plataforma la campaña debe llamarse igual que la carpeta en el primer envío. El backend no cambia.
- Un listado puesto en la carpeta de otra campaña no se detecta. El informe dice arriba para cuál es, y ahí se puede notar.
- La carpeta no dice el territorio, así que la alerta sale con solo compartir el cargo. Dos ediles de localidades distintas también la activan, y el archivo lo advierte.
- Los líderes se comparan por el nombre, sin contar tildes ni mayúsculas. Un nombre escrito distinto no se detecta, y dos personas pueden llamarse igual.
- Lo archivado antes no tiene campaña: hay que preguntar cuál es y moverlo. Mientras tanto no se puede cerrar ni enviar.
