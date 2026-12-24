# Plataforma web de administración

Las pantallas para mirar los resultados de una campaña y revisar los registros dudosos. Flutter Web, sobre la API de `backend/`.

## El concepto

### La web muestra, el backend decide

Qué registro cuenta, cuál está repetido y quién llegó primero lo calcula el backend. La web le pregunta y lo pinta. Si la regla estuviera en los dos lados, un día se cambiaría en uno solo y la web mostraría un número y la app del candidato otro.

Por eso, si al revisar escribes mal una cédula, el mensaje de error que ves es el del backend: la web no tiene su propia copia de la regla.

### Las dos pantallas

**Resultados.** A la izquierda está la campaña como árbol: grupos, líderes y, debajo de cada uno, sus sublíderes. A la derecha, lo que elegiste:

- **Individual** muestra solo lo que esa persona entregó. **Grupal** suma a todos los que tiene por debajo. Ejemplo: si Marta entregó 10, Sara 12 y Luis 5, y los dos están debajo de Marta, la vista individual de Marta dice 10 y la grupal 27.
- **La cuenta completa**, de lo entregado a lo que cuenta. Si Juan entregó 225 y cuentan 195, ahí dice que los 30 que faltan ya venían en otra entrega suya. Ningún registro desaparece sin explicación.
- **El listado**, con el color y la explicación de cada registro.

**Por revisar.** Lo que llegó de una foto o de un audio y todavía no cuenta. Se ve lo que se leyó, se escribe lo correcto y se confirma. Al confirmar uno se abre el siguiente. Para descartar hay que decir el motivo.

### Los colores

| Situación | Color | ¿Cuenta? |
|---|---|---|
| Sin validar | Gris | Sí |
| Repetido, llegó primero | Amarillo | Sí |
| Repetido, llegó después | Rojo | No |
| Duplicado del mismo líder | Azul | No |
| Por revisar | Gris claro | Todavía no |
| Descartado | Gris oscuro | No |

El verde aparece con el módulo de validación en la Registraduría. Cada color va siempre con un ícono y un texto, para quien no los distingue bien. Todos están en un solo archivo: `lib/comun/situaciones.dart`.

### Cómo está organizado

| Carpeta | Qué hay |
|---|---|
| `lib/datos/` | `api.dart` es el único que habla con el backend; `modelos.dart` convierte sus respuestas en objetos |
| `lib/resultados/` | La pantalla de resultados: árbol, resumen y listado |
| `lib/revision/` | La pantalla de los dudosos |
| `lib/campanas/` | La entrada, donde se elige la campaña |
| `lib/comun/` | Lo que comparten: barra de arriba, colores, formatos, avisos de carga y error |

Para leer el código, empieza por `datos/modelos.dart`, sigue con `datos/api.dart` y después `resultados/pantalla_resultados.dart`.

### Por qué hay un intermediario en desarrollo

La web corre en el puerto 8100 y el backend en el 8090. Para el navegador son dos sitios distintos, y por seguridad no deja que uno lea datos del otro sin permiso. En lugar de abrirle ese permiso al backend, `web_dev_config.yaml` hace que el servidor de la web reciba lo que empieza por `/api/` y se lo pase al backend. El navegador ve un solo sitio.

## La práctica

Necesitas Flutter 3.50 o más nuevo y el backend encendido (mira [backend/README.md](../backend/README.md)). En PowerShell, dentro de `web/`:

```powershell
dart run herramientas/datos_de_prueba.dart
flutter run -d chrome
```

La primera línea crea una campaña inventada, y hace falta una sola vez: si la repites, crea otra. La segunda abre la web en Chrome. Se apaga con `q`.

### Qué probar

1. Entra a la campaña de prueba y elige a **Juan Prueba**. Entregó 225 y cuentan 195. Busca en la cuenta dónde están los 30 que faltan.
2. Elige a **Marta Prueba** y cambia entre **Individual** y **Grupal**.
3. Elige a **Julio Prueba**: al final de su listado hay 6 en rojo. Son las mismas 6 que Juan tiene en amarillo.
4. Entra a **Por revisar** y busca la cédula `7900000601`. Intenta confirmarla así: el backend dice por qué no. Cámbiala por `1900000601` y confirma.
5. Vuelve a **Resultados**: hay uno menos por revisar y uno más que cuenta.

### Pruebas automáticas

```powershell
flutter test
```

Usan un backend de mentira, así que no hace falta encender el de verdad.

## Lo que todavía no hace

- **No carga documentos.** Cuando los cargue, en la revisión se verá la foto de la hoja junto al número.
- **No crea campañas, líderes ni grupos.** Por ahora se crean en la página del backend.
- **No filtra el listado por color** ni nombra las hojas repetidas. El backend ya lo está preparando.
- **No tiene inicio de sesión**, igual que el backend: solo se usa en tu PC.
