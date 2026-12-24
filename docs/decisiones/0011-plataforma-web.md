# 0011. Bases de la plataforma web

Fecha: 2026-12-24
Estado: propuesta (se aprueba al unir su pull request)

## Contexto
La plataforma web se hace en Flutter Web, como la app del candidato. Hay que fijar qué se construye primero y cómo se conecta con el backend.

## Decisión
- **Primero resultados y revisión, después la carga de documentos.** El backend ya entrega los datos de esas dos pantallas. La carga necesita dónde guardar los archivos y cómo importar lo que lee el extractor, que todavía no existen.
- **La web no repite reglas del negocio.** Muestra lo que calcula el backend, también los mensajes de error.
- **La web y la API comparten dirección.** En desarrollo lo logra el intermediario de `flutter run`; al publicar, lo hará el servidor. Así no hay que abrir el backend a otros sitios.
- **Lo que se está mirando va en la dirección de la página**, para que sirvan el botón de atrás, recargar y guardar un enlace. Por eso se usa `go_router`.
- **Sin librería de manejo de estado.** Cada pantalla pide sus datos y los muestra. Se agrega una si varias pantallas llegan a compartir cambios al mismo tiempo.
- **La letra va dentro del proyecto** y Flutter se sirve desde el mismo sitio, para no pedirle nada a servidores de terceros en cada visita.

## Consecuencias
- Flutter Web dibuja la página en un lienzo: la primera carga pesa más que la de una página común, y buscar texto con Ctrl + F no funciona igual. Para una herramienta interna alcanza.
- El listado va por páginas de 50, así que filtrar u ordenar lo tiene que hacer el backend.
