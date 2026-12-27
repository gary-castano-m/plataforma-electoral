# 0006. Bases del backend

Fecha: 2026-12-24
Estado: aprobada

## Contexto
El backend empieza con campañas, líderes y apoyos. Hay que fijar versiones, la forma de hablar con la base de datos y cómo se separan las campañas.

## Decisión
- **Spring Boot 4.2 en lugar de 4.1.** La 4.1 tiene soporte gratuito hasta el 31 de julio de 2027 y la 4.2 hasta diciembre de 2027 ([calendario](https://ecorpit.com/spring-boot-4-1-end-of-support-2027/)). Con la 4.1 llegaríamos a las elecciones de octubre sin parches de seguridad.
- **PostgreSQL 18**, la versión por defecto de [Cloud SQL](https://docs.cloud.google.com/sql/docs/postgres/db-versions). Se desarrolla con la misma que se va a usar en la nube.
- **SQL directo (`JdbcClient`) en lugar de JPA.** Con JPA habría que tener cada clase dos veces, una para el dominio y otra con anotaciones para la base, o dejar que la base se meta en el dominio. Lo que más pesa aquí son conteos y repetidos, que en SQL se escriben y se entienden mejor.
- **Flyway** crea y cambia las tablas con archivos numerados. Un archivo ya aplicado no se edita: se agrega otro.
- **La campaña hace parte de las llaves foráneas**, así la base rechaza un apoyo cuyo líder es de otra campaña aunque el código falle.
- **Los líderes forman un árbol sin límite de niveles.** Cada uno guarda quién está encima de él, y el total de cada quien suma a todos los que tiene por debajo.
- **Un grupo es un nombre que encabeza líderes, no un líder más.** Si fuera un líder falso, saldría en los listados como si fuera una persona. Un líder está en un solo grupo a la vez.
- **Lo que un mismo líder entrega dos veces se guarda y se marca, no se rechaza.** Rechazarlo trabaría la carga de una hoja repetida y no dejaría ver que venía repetida.
- **Los repetidos entre líderes se guardan y se calculan al consultar.** Cuenta el que se entregó primero. Todos los que coinciden llevan advertencia: amarillo el primero, rojo los que llegaron después. Los que no se repiten van en gris hasta que la Registraduría los valide; ahí pasan a verde. El backend entrega la situación y la web pone el color. Solo se comparan los confirmados, porque una cédula por revisar puede estar mal leída.

## Consecuencias
- El SQL se escribe a mano: si cambia una columna, hay que cambiarlo en su clase de `persistencia/`.
- La 4.2 también se vence: a finales de 2027 toca subir de versión.
- La seguridad por filas de PostgreSQL y el registro de quién hizo cada cambio quedan para el módulo de usuarios. Hasta entonces el backend no se publica.
- Con 250.000 apoyos inventados, el tope del plan más grande, el resumen por líder tardó unos 1,3 segundos en la máquina de pruebas. Alcanza para empezar; se mejora cuando exista el panel del candidato.
