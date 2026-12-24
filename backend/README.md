# Backend

La API de la plataforma: guarda campañas, líderes y apoyos, y aplica las reglas del negocio. Java 21, Spring Boot 4.2, PostgreSQL 18, arquitectura hexagonal.

## El concepto

### Tres piezas

Una **campaña** es de un candidato. Tiene **líderes**, que pueden tener **sublíderes**, y cada uno trae **apoyos**: personas con nombre y cédula.

```
Campaña A ── Marta (líder) ── Sara (sublíder) ── 12 apoyos
          └─ Julio (líder) ── 30 apoyos
Campaña B ── ...              nunca se mezcla con la A
```

### Los estados de un apoyo

Un dígito mal leído es la cédula de otra persona. Por eso un apoyo no siempre cuenta apenas llega:

| Cómo llegó | Si se ve bien | Si se ve mal (por ejemplo, un celular en vez de la cédula) |
|---|---|---|
| Digitado | `CONFIRMADO` | Se devuelve el error: quien digita está ahí y corrige |
| Archivo (Word, Excel, PDF con texto) | `CONFIRMADO` | `POR_REVISAR`, con lo que se leyó |
| Foto o voz | `POR_REVISAR` | `POR_REVISAR` |

Una persona pasa los `POR_REVISAR` a `CONFIRMADO` (corrigiendo si hace falta) o a `DESCARTADO`. Lo que se leyó al principio se conserva siempre.

`CONFIRMADO` significa que el dato quedó bien capturado. **No** significa que la Registraduría lo haya validado: eso es otro módulo.

### La misma persona en dos listas

Si Marta y Julio traen a la misma persona, se guardan los dos, pero cuenta para el primero que la entregó. Al otro le aparece como *repetido*. Así el candidato no ve el total inflado y se sabe quién trajo repetidos. Entre campañas no se comparan: una persona puede aparecer en dos sin que ninguna se entere.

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

### Probarlo en el navegador

Abre <http://localhost:8080>. En cada operación: clic en ella, **Try it out**, llena los datos, **Execute**. La respuesta sale debajo, en *Server response*.

1. **Crear una campaña.** Copia el `id` que devuelve: es el `campanaId` de todo lo demás.
2. **Crear un líder** dos veces, "Marta Prueba" y "Julio Prueba". Copia los dos `id`.
3. **Registrar un apoyo** de Marta con cédula `1.900.000.101` y origen `DIGITACION`. Queda `CONFIRMADO`.
4. **Registrar el mismo** para Julio. Se acepta.
5. **Registrar otro** de Marta con cédula `7900000102` y origen `FOTO`. Queda `POR_REVISAR` y sin `cedula`, porque una de 10 dígitos no empieza por 7.
6. **Ver el resumen.** Marta: 1 que cuenta y 1 por revisar. Julio: 0 que cuentan y 1 repetido.
7. **Confirmar** el del paso 5 con la cédula `1900000102` y mirar el resumen otra vez: Marta sube a 2.
8. **Registrar** uno con origen `DIGITACION` y cédula `3000000003`. Responde error 400 y explica por qué.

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

- **No tiene inicio de sesión.** Cualquiera que llegue a la API puede ver todas las campañas, así que solo escucha en tu propio PC (`127.0.0.1`). No se publica hasta tener usuarios.
- **No guarda quién hizo cada cambio**, por lo mismo. Sí guarda cuándo.
- **El aislamiento entre campañas** hoy lo dan las consultas (siempre piden la campaña) y las llaves de la base (un apoyo no puede apuntar a un líder de otra campaña). La seguridad por filas de PostgreSQL se suma con el inicio de sesión, cuando la campaña salga del usuario y no de la dirección.
- **No importa el CSV del extractor** ni guarda archivos: es del módulo de carga de documentos.
