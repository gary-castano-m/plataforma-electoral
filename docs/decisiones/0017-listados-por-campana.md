# 0017. Los listados se separan por campaña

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
- Cada campaña lleva su propio `entregas.csv`.
- Al enviar a la plataforma, la campaña sale de la carpeta y no se escribe a mano.

## Consecuencias

- En la plataforma la campaña debe llamarse igual que la carpeta. El backend no cambia.
- Un listado puesto en la carpeta de otra campaña no se detecta. El informe dice arriba para cuál es, y ahí se puede notar.
- Lo archivado antes no tiene campaña: hay que preguntar cuál es y moverlo. Mientras tanto no se puede cerrar ni enviar.
