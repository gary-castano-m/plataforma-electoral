# 0023. Usuarios y permisos por campaña

- Fecha: 2026-12-30
- Estado: propuesta (se aprueba al unir su pull request)

## Contexto

Hasta ahora, quien abriera la plataforma veía todo. Van a usarla cuatro clases de personas que no deben ver lo mismo: el candidato, sus asistentes, los asistentes de Gary y Gary. Y una campaña no puede enterarse de lo que hay en otra.

## Decisión

| Tipo | Campañas | Mira | Sube listados e inscribe líderes | Revisa, corrige y valida | Campañas, fichas, alertas y usuarios |
|---|---|---|---|---|---|
| Candidato | La suya | Sí | No | No | No |
| Asistente del candidato | La suya | Sí | Sí | No | No |
| Asistente administrativo | Las que Gary le asigne | Sí | Sí | Sí | No |
| Administrador (Gary, uno solo) | Todas | Sí | Sí | Sí | Sí |

- **El permiso lo revisa el backend, en una sola puerta.** Cada operación dice qué permiso exige (`@Exige`) y `Porteria` lo revisa antes de dejarla empezar. Una operación que no lo diga queda cerrada. La web esconde lo que no se puede usar, pero eso es comodidad, no seguridad.
- **Una campaña ajena responde lo mismo que una que no existe.** Decir "existe, pero no puedes" ya sería contar algo.
- **Cambiar los datos de un líder ya inscrito pide el permiso de revisar.** Con otra cédula, un asistente del candidato podría apagar una alerta de campañas rivales sin que nadie lo note.
- **La contraseña la escoge cada persona.** Gary entrega una temporal que se ve una vez y solo sirve para escoger la propia. Se guarda cifrada con bcrypt, que no se puede devolver. Mínimo 12 caracteres.
- **Cinco intentos fallidos obligan a esperar 5 minutos.** La respuesta es la misma si el usuario no existe.
- **La sesión va en una cookie que el código de la página no puede leer.** Se cierra enseguida si a la persona la desactivan, le cambian las campañas o le dan otra contraseña.
- **Queda anotado quién hizo qué:** entradas, cambios, documentos abiertos y cédulas consultadas.
- **El extractor y el validador entran con el usuario de quien los usa.** La contraseña se escribe al arrancar, nunca en el comando.

## Alternativas

- **Entrar con Google (Identity Platform o Firebase):** ahorra guardar contraseñas, pero sin internet no se podría entrar, y la plataforma tiene que funcionar así en una reunión. Se puede sumar al publicar, sin cambiar los permisos.
- **Un token (JWT) en lugar de una sesión:** sigue sirviendo hasta que se vence aunque se desactive a la persona, y habría que guardarlo donde el código de la página lo lee.
- **Permisos sueltos por persona:** más flexible, pero con cuatro tipos claros solo agrega formas de equivocarse.
- **Seguridad por filas de PostgreSQL:** sería una segunda cerradura. No entra ahora: hay una sola puerta y una prueba recorre todas las rutas con cada tipo de usuario. Se vuelve a mirar al publicar.

## Consecuencias

- **Todavía no se puede abrir a la red.** Sin HTTPS, la contraseña viajaría legible. El backend sigue escuchando solo en el propio computador. Al publicar hacen falta HTTPS, `COOKIE_SEGURA=true` y un límite de intentos por dirección, porque hoy alguien podría fallar a propósito para hacer esperar a otra persona.
- Las sesiones están en memoria: si el backend se reinicia, todos vuelven a entrar.
- El candidato mira sus resultados en la plataforma. El reporte que puede pedir llegó después, en la [decisión 0025](0025-reporte-en-pdf.md).
- El código del líder (`L-0042`) es el mismo en todas las campañas ([decisión 0020](0020-codigo-y-directorio-de-lideres.md)). Si dos personas de campañas distintas lo comparan, pueden saber que comparten líder.
- Lo que alguien se lleve en una foto de la pantalla no lo evita ningún permiso.
