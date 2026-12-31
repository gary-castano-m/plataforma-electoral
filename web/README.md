# Plataforma web de administración

Las pantallas para subir los documentos de una campaña, revisar los registros dudosos y mirar los resultados. Flutter Web, sobre la API de `backend/`.

## El concepto

### La web muestra, el backend decide

Qué registro cuenta, cuál está repetido y quién llegó primero lo calcula el backend. La web le pregunta y lo pinta. Si la regla estuviera en los dos lados, un día se cambiaría en uno solo y la web mostraría un número y la app del candidato otro.

Por eso, si al revisar escribes mal una cédula, el mensaje de error que ves es el del backend: la web no tiene su propia copia de la regla.

### Las tres pantallas

**Resultados.** A la izquierda está la campaña como árbol: grupos, líderes y, debajo de cada uno, sus sublíderes. A la derecha, lo que elegiste:

- **Individual** muestra solo lo que esa persona entregó. **Grupal** suma a todos los que tiene por debajo. Ejemplo: si Marta entregó 10, Sara 12 y Luis 5, y los dos están debajo de Marta, la vista individual de Marta dice 10 y la grupal 27.
- **La cuenta completa**, de lo entregado a lo que cuenta. Si Juan entregó 225 y cuentan 195, ahí dice que los 30 que faltan venían en 2 hojas repetidas, cuáles son y de qué fecha. Ningún registro desaparece sin explicación.
- **Los archivos que no se leyeron**, por ser idénticos a uno que ya estaba. Van aparte, debajo de la cuenta, porque lo que traían no está sumado en lo entregado.
- **Lo que respondió la Registraduría.** Verde es lo validado: no se repite y vota en el territorio de la campaña. **Fuera del censo** y **Vota en otra parte** no cuentan. Un motivo que está en cero no sale.
- **Un color a la vez.** Al tocar un renglón de la cuenta, o su tramo en la barra, el listado muestra solo esos registros. Se quita con **Ver todos**.
- **El listado**, con el color y la explicación de cada registro, y de dónde salió: fecha, archivo, hoja y renglón, para buscarlo en el papel.

El **aprovechamiento real** es el número grande del recuadro: de todo lo entregado, cuántos pueden votar por esta campaña. Rita entregó 40 y al concejo le sirven 10, porque casi toda su gente vota en los pueblos: 25 %. Debajo está, en cantidades, por qué no cuentan los otros 30. En la lista de líderes va con los números de donde sale: "37,5 %", "15 de 40" y "Faltan 20 por comprobar". Si falta gente por consultar dice "por ahora" y hasta dónde puede subir ([decisión 0027](../docs/decisiones/0027-aprovechamiento-real.md)).

La **calidad** va más abajo y es otra pregunta: si los registros están bien, voten donde voten. La de Rita es 97,5 %, así que no es mala líder. Más abajo, **Dónde vota su gente** dice cuántos tiene en cada municipio, localidad y puesto, y al tocar un lugar el listado muestra solo esos.

**Reporte en PDF** abre en otra pestaña los totales por líder y el motivo de cada resta, de lo que esté elegido: la campaña, un grupo o un líder. Está para todos, también al presentar, y no necesita internet. El porqué está en la [decisión 0025](../docs/decisiones/0025-reporte-en-pdf.md).

**Detallado con filtros** es de uso interno: sale de la campaña, un grupo o un líder. Se marcan las ramas que se quieren en detalle; las demás van en una línea de resumen, y los totales no cambian. De las marcadas salen uno por uno los que no cuentan y, por puesto con su cantidad, los que sí. También se puede pedir todo uno por uno o un solo resultado.

**Detallado solo de lo suyo** es el que se le puede mostrar a un líder: uno por uno los que no le cuentan, con lo que pasó y dónde están en la hoja, y los demás por puesto. No nombra a otros líderes. Los dos son para el administrador y sus asistentes, y desaparecen al presentar, porque llevan nombres y cédulas. El porqué está en la [decisión 0026](../docs/decisiones/0026-reportes-detallados.md).

**Por reevaluar** sale en quien tiene muchas fallas, con el motivo y si viene mejorando. Lo ven el administrador y sus asistentes, nunca el candidato, y desaparece al presentar. El porqué está en la [decisión 0024](../docs/decisiones/0024-calidad-y-aprovechamiento.md).

Ahí mismo se arma la campaña. Lo que se agrega queda donde estás parado: en **Toda la campaña**, líderes y grupos; en un grupo, líderes de ese grupo; en un líder, sus sublíderes, que a su vez pueden tener otros. **Cambiar de grupo** solo sale en los líderes, porque un sublíder va en el grupo del suyo. Al inscribir a alguien se pueden anotar su cédula, su celular y su apodo; ninguno es obligatorio. Si se parece a uno que ya está, pregunta antes de crearlo.

**La ficha del candidato** se llena al crear la campaña y se cambia en **Toda la campaña**. Pregunta el cargo, el nombre, el lugar y el partido. El lugar depende del cargo: un edil pide hasta la localidad, y una gobernación solo el departamento. Hace falta para validar, porque solo cuenta quien vota donde el candidato aspira. Ejemplo: alguien que vota en Turbaco no le sirve a un candidato al concejo de Cartagena, pero sí a uno a la gobernación de Bolívar.

**Al presentar** se puede cambiar la ficha sin salir de la presentación: el nombre, el color y los totales cambian enseguida. Los registros que ya se consultaron en la Registraduría se vuelven a comparar con el territorio nuevo. Los que no se han consultado siguen contando igual, porque todavía no se sabe dónde votan.

**El color del partido** pinta la barra de arriba, los botones y los enlaces de esa campaña. No toca los colores de los registros ni las alertas. Si el partido no se sabe, todo queda neutro, y siempre se puede escoger otro color. El porqué está en la [decisión 0021](../docs/decisiones/0021-ficha-del-candidato-y-color-del-partido.md).

En el listado, cada registro confirmado tiene **Corregir**, por si se leyó mal. En una campaña de edil también puede salir **Decir la localidad**: la Registraduría dice el puesto, pero no en qué localidad queda. Se dice una vez y sirve para todos los que votan en ese puesto.

**Por revisar.** Lo que llegó de una foto o de un audio y todavía no cuenta. Se ve lo que se leyó, se escribe lo correcto y se confirma. Al confirmar uno se abre el siguiente. Para descartar hay que decir el motivo.

Si el registro salió de un documento, la hoja se ve al lado, con el número de renglón que hay que buscar. En una pantalla angosta se abre en otra pestaña, y un Word o un Excel se descarga, porque el navegador no los muestra.

Hay dos casos que se parecen y no son lo mismo:

- **La duda es nuestra.** En la hoja dice `45.000.503` y la máquina leyó `45.000.583`. Se corrige mirando la hoja y se confirma.
- **El error es del líder.** En la hoja dice `190.000.050`, que tiene 9 dígitos y no puede ser una cédula. No se adivina: se toca **Así está escrita en la hoja**. Queda guardada, no cuenta y se explica. Cuando el líder averigüe el número, se corrige desde **Corregir cédulas mal escritas**, en Resultados.

**Documentos.** Lo primero es **buscar a quien entrega**, por cédula, celular, nombre o apodo. Ejemplo: Marta trajo un listado hace un mes y te lo dio a ti. Hoy trae otro, y la recibe alguien que no la conoce. Sin buscar, la inscribiría de nuevo y la campaña tendría dos Martas, cada una con la mitad de sus registros. Al buscar sale quién es, su código, para quién trabaja y cuánto ha entregado: se toca **Es este**, o se inscribe si de verdad no está.

Después se dice qué día los entregó, quién los recibe y cuáles archivos, con el botón o arrastrándolos. Nada se envía hasta tocar **Subir**, por si el líder no era el correcto. Debajo queda la lista de lo recibido:

- **Por leer:** está guardado, pero sus registros todavía no se han sacado.
- **Leído:** sus registros ya están en la campaña. Si se retira, dejan de contar y cada uno dice por qué.
- **Repetido:** es exactamente el mismo archivo que ese líder ya había entregado, aunque tenga otro nombre. Queda en la lista y no se lee otra vez.
- **Retirado:** se subió por error. No se borra: queda con el motivo.

La fecha se pregunta porque no siempre es la de hoy. Si Juan entregó el lunes y Marta el martes, una persona que está en los dos listados cuenta para Juan, aunque el de Marta se haya subido antes.

**Un listado para dos campañas.** Si un líder trae en la misma hoja gente para la gobernación y para edil, se sube en una y se toca **Asignar a otra campaña** (el ícono de la flecha que se divide). No hay que leerlo otra vez, y cada campaña cuenta solo a los suyos. Pide confirmar que esas personas también autorizaron al otro candidato, y no deja asignarlo a uno que compita.

Dos fotos distintas de la misma hoja son archivos distintos, así que aquí no salen como repetidas. Esas se descubren después, al comparar las cédulas.

### Los usuarios

Cada persona entra con su usuario y ve lo que le corresponde:

- **Candidato:** los resultados de su campaña, y nada más.
- **Asistente del candidato:** además sube listados e inscribe líderes de esa campaña.
- **Asistente administrativo:** además revisa y corrige, en las campañas que le asignes.
- **Administrador:** todo, y es el único que ve las alertas, crea campañas y maneja usuarios.

Los usuarios se manejan en **Tu cuenta** (arriba a la derecha), **Usuarios**. Al crear uno sale una contraseña temporal, una sola vez. La persona la cambia al entrar. Si la olvida, **Dar otra contraseña**. Con **Desactivar** deja de poder entrar en ese momento, y lo que hizo se conserva. **Ver qué ha hecho** muestra sus entradas y sus cambios.

La web esconde lo que cada quien no puede usar, pero quien de verdad lo impide es el backend ([decisión 0023](../docs/decisiones/0023-usuarios-y-permisos-por-campana.md)).

### Los colores

| Situación | Color | ¿Cuenta? |
|---|---|---|
| Sin validar | Gris | Sí |
| Repetido, llegó primero | Amarillo | Sí |
| Repetido, llegó después | Rojo | No |
| Duplicado del mismo líder | Azul | No |
| Por revisar | Gris claro | Todavía no |
| Cédula mal escrita | Morado | No, hasta que se corrija |
| Descartado | Gris oscuro | No |

El verde aparece con el módulo de validación en la Registraduría. Cada color va siempre con un ícono y un texto, para quien no los distingue bien. Todos están en un solo archivo: `lib/comun/situaciones.dart`.

### La alerta entre campañas rivales

Si dos campañas para la misma elección comparten un líder, o a la misma gente, sale una alerta roja al abrir la plataforma, con lo que pasó y con quién. Desde ahí se ve a cada líder, las personas en común, y se marca como atendida.

Dentro de una campaña solo sale un botón rojo con cuántas hay, sin nombres. Es a propósito: esa pantalla se la puedes estar mostrando a un candidato, y el detalle le revelaría datos de su rival.

**Antes de mostrarle la pantalla a un candidato, toca Presentar** (el ícono de la pantalla con una flecha, arriba a la derecha). Mientras dura se esconden las alertas, las demás campañas y los botones para cambiar la estructura, y no se puede salir de esa campaña ni con el botón de atrás. Sigue activo al recargar. Se quita con el mismo ícono o cerrando la pestaña. Evita un descuido, pero no es una cerradura: si el candidato va a usarla él mismo, que entre con su propio usuario.

La web pregunta cada minuto y después de cada cambio, así que una alerta nueva sale sola.

### Los líderes por aclarar

Un líder puede trabajar para el candidato a la alcaldía y para el de la gobernación. No son rivales, así que no hay alerta, pero conviene saber que es la misma persona. Si dos líderes de campañas distintas se parecen, la entrada pregunta. Con **Sí, es la misma persona** quedan con un solo código, como `L-0042`, y cada campaña conserva lo suyo. Con **No, son dos personas** no se vuelve a preguntar. Al igual que las alertas, esto nunca sale dentro de una campaña.

### Cómo está organizado

| Carpeta | Qué hay |
|---|---|
| `lib/datos/` | `api.dart` es el único que habla con el backend; `modelos.dart` convierte sus respuestas en objetos |
| `lib/resultados/` | La pantalla de resultados: árbol, resumen, listado y los botones para agregar líderes y grupos |
| `lib/revision/` | La pantalla de los dudosos |
| `lib/documentos/` | La pantalla de carga: el formulario y la lista de lo recibido |
| `lib/lideres/` | Buscar a un líder en el directorio, inscribirlo y completar sus datos |
| `lib/campanas/` | La entrada, donde se elige o se crea la campaña |
| `lib/sesion/` | Entrar, escoger la contraseña y saber qué puede hacer quien entró |
| `lib/usuarios/` | Crear usuarios y ver qué ha hecho cada uno |
| `lib/alertas/` | La alerta entre campañas rivales: completa en la entrada y sin nombres dentro de una campaña |
| `lib/presentacion/` | El modo para mostrarle una campaña a su candidato |
| `lib/comun/` | Lo que comparten: barra de arriba, colores, formatos, avisos de carga y error |

Para leer el código, empieza por `datos/modelos.dart`, sigue con `datos/api.dart` y después `resultados/pantalla_resultados.dart`.

### Por qué hay un intermediario en desarrollo

La web corre en el puerto 8100 y el backend en el 8090. Para el navegador son dos sitios distintos, y por seguridad no deja que uno lea datos del otro sin permiso. En lugar de abrirle ese permiso al backend, `web_dev_config.yaml` hace que el servidor de la web reciba lo que empieza por `/api/` y se lo pase al backend. El navegador ve un solo sitio.

## La práctica

Necesitas Flutter 3.50 o más nuevo y el backend encendido (mira [backend/README.md](../backend/README.md)). En PowerShell, dentro de `web/`:

```powershell
flutter run -d chrome
```

Abre la web en Chrome. La primera vez entra con el usuario y la contraseña temporal que muestra la consola del backend, y escoge la tuya. Se apaga con `q`.

Para tener qué mirar, abre otra terminal en `web/`:

```powershell
dart run herramientas/datos_de_prueba.dart
```

Pide tu usuario y tu contraseña, y crea dos campañas inventadas, una al concejo y otra a la gobernación. Hace falta una sola vez: si la repites, crea otras dos.

### Qué probar

1. Entra a la campaña de Eva Prueba y elige a **Juan Prueba**. Entregó 225 y cuentan 195. La cuenta dice cuáles 2 hojas venían repetidas. Toca **Duplicado del mismo líder**: quedan solo esos 30.
2. Elige a **Marta Prueba** y cambia entre **Individual** y **Grupal**.
3. Elige a **Julio Prueba**: toca **Repetido, llegó después** y quedan 6 en rojo. Son las mismas 6 que Juan tiene en amarillo.
4. Entra a **Por revisar** con la ventana ancha y elige **Persona Azul Ficticia**. Se leyó `45.000.583`; mira el renglón 3 de la foto y corrígela. Después elige **Persona Negro Ficticia**: el número está escrito así, con 9 dígitos. Toca **Así está escrita en la hoja**.
5. Vuelve a **Resultados**: hay dos menos por revisar, uno más que cuenta y una cédula mal escrita más.
6. Entra a **Documentos**, escribe `Juan` en **Nombre o apodo** y toca **Buscar**. En **Juan Prueba** toca **Es este** y sube `listado-pdf.pdf` y `foto-planilla.jpg`, que están en `extractor/samples/listados/`. Son inventados.
7. Copia `listado-pdf.pdf` con otro nombre y súbelo también: queda como **Repetido**.
8. Sube `listado-viejo.doc`: no se guarda y dice por qué.
9. Retira uno con el ícono de la caneca. Pide el motivo y lo deja en la lista.
10. Toca los cuatro cuadros de arriba a la izquierda y crea una campaña con **Nueva campaña**. Agrega un líder, entra en él y agrégale un sublíder. Vuelve a **Toda la campaña**, crea un grupo y mete ahí al líder con **Cambiar de grupo**: el sublíder se va con él.
11. En **Toda la campaña**, toca **Completar la ficha del candidato** y elige **Edil**: pide departamento, municipio y localidad. Cambia a **Gobernación**: solo pide el departamento.
12. En cualquier registro toca **Corregir**, quítale un dígito a la cédula y guarda: el backend no lo acepta y dice por qué, sin borrar lo que escribiste.
13. Crea dos campañas, dales el mismo cargo y territorio, y agrega un líder con el mismo nombre en las dos. En la segunda aparece el botón rojo. Tócalo, lee la alerta, entra a cada líder y anota su cédula en **Sus datos**: con la misma, la alerta queda confirmada; con dos distintas, desaparece.
14. En **Documentos** toca **Es otro**, busca `Juan Prueva`, con v, y aparece Juan. Toca **No es ninguno, inscribirlo** e inscríbelo: pregunta si no será el que ya está. Cancela, para no dejarlo dos veces.
15. En **Tu cuenta**, **Usuarios**, crea un **Candidato** para la campaña de Eva Prueba y copia su contraseña. Abre una ventana de incógnito en <http://localhost:8100>, entra con ella y escoge otra. Solo ve los resultados. Vuelve a tu ventana y desactívalo: en la de incógnito, al tocar **Actualizar**, lo saca.
16. En la campaña de Eva Prueba compara a **Rita Prueba** con **Omar Prueba**. A Rita le cuentan menos, pero su calidad es alta. Omar sale **Por reevaluar**, con el motivo.
17. En Rita, toca **TURBACO** en **Dónde vota su gente**: el listado queda en esos 10. **Ver todos** lo quita.
18. En **Documentos**, asigna `listado de los pueblos.csv` a la campaña de Gil Prueba. Entra a esa campaña: a Rita le cuentan 39 de 40, sin haber subido nada otra vez.

### Pruebas automáticas

```powershell
flutter test
```

Usan un backend de mentira, así que no hace falta encender el de verdad.

## Lo que todavía no hace

- **No lee los documentos que se suben.** Quedan por leer hasta que el extractor los lee y manda sus registros.
- **No valida.** Las consultas a la Registraduría las hace el programa de `validador/`, con una persona en el captcha. La web muestra lo que respondió.
- **No cambia nombres ni borra** campañas, líderes o grupos, ni pasa un sublíder de un líder a otro. El backend todavía no lo permite, así que revisa el nombre antes de guardar.
- **No se abre desde otro computador.** Falta publicarla con HTTPS.
- **No manda reportes por correo.** El PDF se abre en otra pestaña y desde ahí se guarda o se imprime.
