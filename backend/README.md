# Backend

La API de la plataforma: guarda campañas, líderes y apoyos, y aplica las reglas del negocio. Java 21, Spring Boot 4.2, PostgreSQL 18, arquitectura hexagonal.

## Los puestos de votación

`GET /api/puestos` trae los 639 puestos de los 46 municipios de Bolívar, de la lista de las elecciones nacionales de 2026. La de 2023 también está guardada, sin vigencia. Se puede filtrar por `municipio` y por una parte del `nombre`. Son datos públicos, así que la lista es una sola para todas las campañas.

- **Los puestos cambian en cada elección.** Cada una trae su lista y solo una está vigente. La nueva entra en otra migración, que le quita la vigencia a la anterior sin borrarla.
- **El mismo municipio se escribe de varias formas.** La Registraduría dice `MOMPOS` y el DANE, `SANTA CRUZ DE MOMPOX`. La plataforma sabe que son el mismo; si no, un voto válido saldría fuera del territorio.
- **Para edil, la lista sugiere la localidad del puesto** (`localidadSugerida`), pero no la decide: una persona la confirma, porque las localidades de Cartagena pueden cambiar antes de 2027.

## Reconocer a un líder, aunque no dé su cédula

Marta trajo un listado hoy y vuelve en un mes. Ese día la recibe un asistente que no la conoce. Antes de inscribirla la busca en el **directorio**, `GET /lideres/directorio`, que compara la cédula, luego el celular y luego el nombre o el apodo, y dice cuántos documentos ha entregado y cuándo fue el último.

- Cada líder o sublíder recibe un **código**, como `L-0042`. La cédula, el celular y el apodo son opcionales. Para los apoyos la cédula sigue siendo obligatoria.
- Si alguien de la campaña se parece, crear al líder responde `409` y dice quién es. Si de verdad es otra persona, se repite con `esOtraPersona: true`. Lo mismo pasa con los sublíderes que vienen en una hoja.
- Entre campañas nadie se une solo. `GET /api/identidades/por-aclarar` pregunta "¿es el mismo?", y se responde con `/union` o `/distincion`. Al unirlos quedan con el código más antiguo. `/separacion` deshace una unión equivocada.
- `/api/identidades` compara campañas: es solo para quien administra. El directorio de una campaña no muestra a los de otra.
- Al subir un documento se puede anotar `recibidoPor`: quién lo recibió de manos del líder.

## El concepto

### Tres piezas

Una **campaña** es de un candidato. Se crea con su ficha: nombre, cargo, territorio y quién lo avala, que se escoge de `GET /api/partidos`. Tiene **líderes**, que pueden tener **sublíderes**, y estos los suyos, sin límite de niveles. Cada uno trae **apoyos**: personas con nombre y cédula.

```
Campaña A ── Marta (líder): 10 apoyos
          │    └─ Sara (sublíder): 12 apoyos
          │         └─ Luis (sublíder de Sara): 5 apoyos
          └─ Julio (líder): 30 apoyos
Campaña B ── ...              nunca se mezcla con la A
```

### Los grupos

Varios líderes pueden venir juntos bajo un nombre. El grupo "Nueva Generación" puede tener 8 líderes, 3 de ellos con sublíderes. El grupo **no es una persona**: no entrega apoyos, solo encabeza a quienes sí.

- Es opcional: un líder está en un grupo o en ninguno.
- Al grupo entra el líder, y sus sublíderes entran con él.
- Tiene sus propios totales y su listado. Si dos de sus líderes traen a la misma persona, en el grupo cuenta una sola vez.

### Los estados de un apoyo

Un dígito mal leído es la cédula de otra persona. Por eso un apoyo no siempre cuenta apenas llega:

| Cómo llegó | Si se ve bien | Si se ve mal (por ejemplo, un celular en vez de la cédula) |
|---|---|---|
| Digitado | `CONFIRMADO` | Se devuelve el error: quien digita está ahí y corrige |
| Archivo (Word, Excel, PDF con texto) | `CONFIRMADO` | `POR_REVISAR`, con lo que se leyó |
| Foto o voz | `POR_REVISAR` | `POR_REVISAR` |

Una persona pasa los `POR_REVISAR` a `CONFIRMADO` (corrigiendo si hace falta) o a `DESCARTADO`. Lo que se leyó al principio se conserva siempre.

Hay un cuarto estado, `MAL_ESCRITA`: el número se lee perfectamente, pero en la hoja escribieron uno que no puede ser una cédula, por ejemplo de 9 dígitos. No es una duda nuestra, así que no se corrige ni se adivina. Se guarda como está, no cuenta y se explica. Si el líder consigue el número correcto, se confirma con ese y empieza a contar.

`CONFIRMADO` significa que el dato quedó bien capturado. **No** significa que la Registraduría lo haya validado: eso es otro módulo.

### Qué trae cada apoyo

Solo son necesarios el **nombre** y la **cédula**. El **celular** y el **puesto de votación** son opcionales: si faltan o se leyeron mal, el apoyo vale igual.

El puesto se guarda como `puestoReportado`, porque es lo que la persona dijo. El oficial lo dará la Registraduría y va en otro campo. Tenerlos separados sirve justamente para compararlos: si Ana escribió "Colegio A" y la Registraduría dice "Colegio B", hay que avisarle.

La firma no se guarda como dato: queda en la hoja, y en su imagen cuando exista el módulo de carga.

### La misma persona en dos listas

Si Marta entrega a una persona y después Julio entrega a la misma, se guardan los dos registros, pero cuenta solo para Marta. Los dos salen con advertencia:

| Situación | Color en la web | Qué pasa |
|---|---|---|
| `SIN_VALIDAR` | Gris | No aparece en ningún otro listado, pero falta consultarla en la Registraduría. Cuenta |
| `REPETIDO_PRIMERO` | Amarillo | Otro líder también la entregó, pero este fue el primero. Cuenta |
| `REPETIDO_DESPUES` | Rojo | Otro líder la entregó antes. No cuenta |
| `DUPLICADO_PROPIO` | Aparte | El mismo líder ya la había entregado. No suma otra vez |
| `POR_REVISAR` | Gris | Falta que una persona lo mire. Todavía no se compara |
| `MAL_ESCRITA` | Aparte | El número de la hoja no puede ser una cédula. No cuenta hasta que se corrija |

El registro de Marta **cambia solo**: era `SIN_VALIDAR` y pasa a `REPETIDO_PRIMERO` cuando llega el de Julio. Por eso la situación no se guarda en la base, se calcula cada vez que se consulta. Si se guardara, habría que acordarse de corregir el de Marta cada vez que otro líder entrega algo.

**Una hoja que llega dos veces.** Juan entrega 150 registros el lunes. El martes entrega 75, pero 30 vienen de dos hojas que ya había entregado. Los 30 se guardan como `DUPLICADO_PROPIO`, con la fecha de la primera entrega. El resumen dice 225 entregados, 30 duplicados y 195 que cuentan. No salen en rojo ni en amarillo porque nadie más trajo a esas personas.

Todavía no hay **verde**. Verde va a significar dos cosas a la vez: no se repite y la Registraduría ya la validó. Llega con el módulo de validación. Pintarla de verde antes sería prometer algo que nadie ha comprobado.

Un sublíder se compara igual que un líder, también contra el líder al que pertenece. Entre campañas no se compara nada: una persona puede aparecer en dos sin que ninguna se entere.

### Los documentos

Un documento es el archivo que entregó un líder: un PDF, una foto, un Word, un Excel. Se guarda en dos partes: la **ficha** (de quién es, cuándo lo entregó, cómo se llama) va en PostgreSQL, y el **archivo** va en un almacén, que en tu PC es la carpeta `backend/documentos-locales/`. Git la ignora.

| Estado | Qué significa |
|---|---|
| `POR_LEER` | Está guardado y falta sacar sus registros |
| `LEIDO` | Sus registros ya están en la campaña |
| `REPETIDO` | El mismo líder ya había entregado ese archivo. No se lee otra vez |
| `RETIRADO` | Se subió por error. Queda anotado, con el motivo |

¿Cómo sabe que es el mismo si le cambiaron el nombre? Por la **huella**: un cálculo (SHA-256) que convierte el contenido en 64 caracteres. Si cambia un solo byte, la huella sale distinta. Por eso reconoce copias exactas, pero no otra foto de la misma hoja.

**De la hoja a la campaña.** Quien lee el documento manda sus renglones a `POST /documentos/{id}/lectura`, y de cada uno dice cómo le fue:

| Resultado | Qué pasa con el registro |
|---|---|
| `LISTO` | Entra `CONFIRMADO`: dos lecturas coincidieron y tiene forma de cédula |
| `DUDOSO` | Entra `POR_REVISAR`, con el motivo de la duda |
| `MAL_ESCRITO` | Entra `MAL_ESCRITA` |
| `REPETIDO` | Con cédula entra `CONFIRMADO` y el backend calcula la repetición. Sin cédula, porque hubo dudas las dos veces, entra `DESCARTADO` con el motivo: se revisa solo el primero |

El backend le vuelve a mirar la forma a cada número. Si uno viene como `LISTO` y no la cumple, va a revisión. Un documento se lee una sola vez, y sus renglones se guardan todos o ninguno.

Si la hoja dice quién recogió las firmas, el registro queda a nombre de ese sublíder. Si no existe, la lectura se rechaza y dice qué nombre falta, porque puede ser un nombre mal leído. Con `crearSublideres=true` se crean.

Si se retira un documento que ya se había leído, sus registros dejan de contar y cada uno dice por qué.

### El resumen

Por cada líder y sublíder trae lo **propio** y el total **con sus sublíderes**, que suma a todos los que tiene por debajo: cantidad, porcentaje de lo entregado y una descripción en palabras. En el ejemplo de arriba, lo propio de Marta son 10, y con sus sublíderes son 27: los 10 suyos, los 12 de Sara y los 5 de Luis.

### Todo se explica

De cada registro que no cuenta se dice por qué. Hay dos niveles:

- **Por registro:** el campo `advertencia`. Por ejemplo: "Duplicado: Juan ya la había entregado el 21/12/2026 (lunes.pdf, hoja 3, renglón 1). No suma otra vez."
- **Por líder, grupo o campaña:** la consulta `explicacion`, que va de lo entregado a lo que cuenta. En el ejemplo de Juan: "Se entregaron 225 y cuentan 195. No cuentan 30: 30 de 2 hojas repetidas." Debajo dice cuáles hojas eran y de qué hoja anterior son copia.
- **En PDF, para entregar:** la consulta `reporte`, con los mismos filtros de `explicacion`. Lleva la cuenta general, una tabla por líder y por qué se le restó a cada uno. El porqué está en la [decisión 0025](../docs/decisiones/0025-reporte-en-pdf.md).
- **Detallado, con lo que no cuenta uno por uno y lo que cuenta por puesto:** `GET /lideres/{id}/reporte` es solo lo que entregó ese líder, para mostrárselo. `GET /reporte/detallado`, también debajo de `/grupos/{id}` y `/lideres/{id}`, trae a toda la gente y es de uso interno: `con` y `sin` dicen qué ramas se detallan; `todosUnoPorUno` lista también los que cuentan, y `situacion`, un solo resultado. Llevan nombres y cédulas, así que piden el permiso de procesar. El porqué está en la [decisión 0026](../docs/decisiones/0026-reportes-detallados.md).

Si el líder entregó dos veces el mismo archivo, la copia no se lee y sus registros no están en "entregados". La explicación la nombra aparte, en `archivosRepetidos`, y dice cuántos registros traía.

Entregado menos todas las restas da siempre lo que cuenta. Para que eso se pueda decir, cada apoyo guarda su fecha de entrega y, si viene de un documento, el archivo, la hoja y el renglón. Descartar un registro también pide el motivo.

Una hoja es **repetida** si al menos 3 de sus personas, y el 80 % de las que trae, ya estaban juntas en otra hoja del mismo líder. Es el mismo criterio del extractor ([decisión 0009](../docs/decisiones/0009-hojas-y-registros-repetidos.md)).

"El primero que la entregó" se decide con la **fecha de entrega**, no con el momento en que se registra: una planilla que llegó el lunes y se sube el jueves sigue siendo del lunes.

### Ver los registros

El listado de registros también se puede ver de las dos formas, para cualquier líder o sublíder: solo lo suyo, o con `conSublideres=true` lo suyo y lo de todos los que tiene por debajo. Con `grupoId` se ve el listado de un grupo completo. Cada registro dice quién lo entregó (`entregadoPor`). Con `situacion` se ven solo los de un color, por ejemplo `REPETIDO_DESPUES`.

Con `departamento`, y si se quiere `municipio`, `localidad` y `puesto`, se ven solo los que votan ahí.

### Calidad y aprovechamiento

Son dos preguntas. El **aprovechamiento real**: de todo lo entregado, ¿cuántos pueden votar por esta campaña? Es `(cuentan − porComprobar) / entregados`, con los totales de `GET /resumen` ([decisión 0027](../docs/decisiones/0027-aprovechamiento-real.md)). La **calidad**: ¿los registros están bien, voten donde voten? La responde `GET /calidad` para la campaña, un líder o un grupo, y también trae la calidad de cada entrega y cuánta gente vota en cada puesto.

`GET /por-reevaluar` trae a quienes tienen una calidad baja, con el motivo. Los límites son `plataforma.calidad` en `application.yaml`: 70 % y al menos 30 registros consultados. Para probar otros sin tocar el archivo están `CALIDAD_MINIMA` y `CALIDAD_MINIMO_CONSULTADOS`.

### Un listado para varias campañas

`GET /documentos/{id}/campanas` dice a qué otras campañas se le puede asignar un listado, y por qué no a las demás. `POST /documentos/{id}/campanas/{otra}` lo asigna: exige `autorizado: true` y responde `409` si compiten o si allá hay un líder parecido. Cada campaña recibe su copia. Las copias se reconocen por `listado_id` y `renglon_id`, que nunca salen en una respuesta. El porqué está en la [decisión 0024](../docs/decisiones/0024-calidad-y-aprovechamiento.md).

### Quién puede hacer qué

Hay cuatro tipos de usuario: administrador, asistente administrativo, asistente del candidato y candidato. Ejemplo: Luis es asistente de la candidata Eva. Puede subir un listado a la campaña de Eva, pero si pide la de Leo recibe "No existe esa campaña", la misma respuesta que para una inventada.

Son dos preguntas distintas. **Autenticar** es saber quién eres (usuario y contraseña). **Autorizar** es decidir qué puedes hacer (tu tipo y tus campañas). Las dos se responden en `Porteria`, antes de que la operación empiece:

| Respuesta | Qué pasó |
|---|---|
| 401 | No has entrado, o tu sesión terminó |
| 403 | Entraste, pero tu tipo de usuario no puede hacer eso |
| 404 | Esa campaña no existe, o no es tuya. No se dice cuál de las dos |

Cada operación lleva su permiso escrito encima, con `@Exige`. Si alguien agrega una y lo olvida, queda cerrada para todos. `PermisosTest` recorre todas las rutas con cada tipo de usuario.

La tabla completa y el porqué están en la [decisión 0023](../docs/decisiones/0023-usuarios-y-permisos-por-campana.md).

### Por qué hexagonal

Las reglas de arriba no dependen de si los datos llegan por HTTP ni de si se guardan en PostgreSQL. La arquitectura hexagonal pone eso por escrito: las reglas van en el centro, y lo demás se conecta desde afuera.

```
   web  ──►  aplicacion  ──►  dominio
(HTTP)      (los pasos)      (las reglas)
                 │
                 ▼
              puertos  ◄──  persistencia
          (lo que necesito)  (cómo lo hace PostgreSQL)
```

| Carpeta | Qué hay | Ejemplo |
|---|---|---|
| `dominio/` | Las reglas, en Java puro | "Una cédula de 10 dígitos empieza por 1" |
| `aplicacion/` | Los pasos de cada operación | "Revisa que la campaña esté activa, busca al líder, guarda" |
| `aplicacion/puertos/` | Interfaces: lo que la aplicación necesita guardar y buscar | `Apoyos` |
| `infraestructura/web/` | Recibe HTTP y responde JSON | `ApoyosController` |
| `infraestructura/persistencia/` | El SQL que cumple los puertos | `ApoyosPostgres` |

`ArquitecturaTest` lo vigila: si alguien usa Spring o SQL dentro de `dominio/`, las pruebas fallan.

Para leer el código, empieza por `dominio/Cedula.java` y `dominio/Apoyo.java` junto con sus pruebas. Después sigue un apoyo de punta a punta: `ApoyosController` → `GestionApoyos` → `Apoyo` → `ApoyosPostgres`.

## La práctica

Necesitas el JDK 21 y **Docker Desktop abierto**. En PowerShell, dentro de `backend/`:

```powershell
.\mvnw.cmd spring-boot:run
```

La primera vez descarga Maven y las dependencias. El comando también levanta PostgreSQL y crea las tablas. Está listo cuando dice `Started BackendApplication`. Se apaga con `Ctrl + C`; los datos quedan guardados.

### Entrar por primera vez

La consola muestra un recuadro con el usuario `gary` y una contraseña temporal. Entra con ella en la web, que te pide escoger la tuya. Mientras no la escojas, cada vez que enciendas el backend sale una nueva. Los demás usuarios se crean en la web.

**Si olvidas la tuya**, enciéndelo una vez así, y la consola muestra otra temporal:

```powershell
$env:RECUPERAR_ADMINISTRADOR = "true"
.\mvnw.cmd spring-boot:run
```

Después cierra esa terminal: la variable se olvida con ella.

Si dice `Port 8090 was already in use`, otro programa usa ese puerto. Elige otro solo para esa ventana y abre ese mismo número en el navegador: `$env:SERVER_PORT = "8091"`.

### Probarlo en el navegador

Primero escoge tu contraseña en la web. Después abre <http://localhost:8090> y ejecuta **Entrar** con tu usuario. En cada operación: clic en ella, **Try it out**, llena los datos, **Execute**. La respuesta sale debajo, en *Server response*.

1. **Crear una campaña.** Copia el `id` que devuelve: es el `campanaId` de todo lo demás.
2. **Crear un líder** dos veces, "Marta Prueba" y "Julio Prueba". Copia los dos `id`.
3. **Registrar un apoyo** de Marta con cédula `1.900.000.101` y origen `DIGITACION`. Queda `CONFIRMADO` y `SIN_VALIDAR` (gris).
4. **Registrar el mismo** para Julio. Se acepta, pero sale `REPETIDO_DESPUES` (rojo) y la advertencia nombra a Marta. En **Ver los apoyos**, el de Marta pasó a `REPETIDO_PRIMERO` (amarillo).
5. **Registrar otro** de Marta con cédula `7900000102` y origen `FOTO`. Queda `POR_REVISAR` y sin `cedula`, porque una de 10 dígitos no empieza por 7.
6. **Ver los totales.** Marta entregó 2: 1 cuenta (50 %) y 1 está por revisar (50 %). Julio entregó 1 y no cuenta ninguno.
7. **Confirmar** el del paso 5 con la cédula `1900000102` y mirar los totales otra vez: a Marta le cuentan 2 (100 %).
8. **Registrar** uno con origen `DIGITACION` y cédula `3000000003`. Responde error 400 y explica por qué.
9. **Crear un grupo** "Nueva Generación", copiar su `id` y **meter** a Marta y a Julio. En los totales del grupo: 2 líderes, 3 entregados y 2 que cuentan, porque la persona repetida suma una sola vez.

Usa siempre datos inventados.

### Pruebas automáticas

```powershell
.\mvnw.cmd test
```

También necesitan Docker, porque corren contra un PostgreSQL de verdad que se crea y se borra solo.

### Empezar con la base vacía

```powershell
docker compose down -v
```

Borra **todos** los datos de desarrollo.

## Lo que todavía no hace

- **No se puede abrir a la red.** Falta HTTPS: sin él, la contraseña viajaría legible. Por eso solo escucha en tu propio PC (`127.0.0.1`).
- **No manda los reportes por correo.** Son tres, en PDF: el resumido, el detallado con filtros y el detallado de un líder.
- **No consulta la Registraduría por sí solo.** Lo hace una persona con el [validador](../validador/README.md); aquí se guarda la respuesta y se decide si cuenta.
