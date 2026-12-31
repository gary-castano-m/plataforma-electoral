# Extractor

Etapas 1 y 2 del proceso: le das una carpeta con los listados de los líderes (Word, PDF, Excel, fotos) y te devuelve un CSV con las cédulas listas para validar y otro con lo que debe mirar una persona.

## El concepto

### El problema: muchos formatos, una sola pregunta

Un líder manda un Word, otro una foto de la planilla y otro un Excel. La pregunta siempre es la misma: ¿qué cédula y qué nombre hay en cada renglón? Si las reglas para reconocer una cédula se escribieran dentro del lector de cada formato, habría que corregirlas en cinco partes cada vez que cambiaran.

Por eso el trabajo se parte en dos. Primero, un **lector** por formato convierte el archivo en *filas de texto*. Después, unas **reglas** únicas miran esas filas sin saber de dónde salieron.

```
carpeta -> router -> lector de Word  -+
                     lector de PDF    +-> filas -> reglas -> cedulas.csv
                     lector de Excel  |                   -> revision.csv
                     OCR (fotos)     -+
```

Es la misma idea de la arquitectura hexagonal del backend: el centro (`reglas.py`) no conoce los detalles de afuera.

### Texto digital y foto no son lo mismo

En un Word, el número `1.900.000.101` está guardado como texto: leerlo es copiarlo y no hay error posible de lectura. En una foto solo hay puntos de colores, y el OCR *adivina* qué letra forman. Un PDF puede ser cualquiera de los dos, así que el lector revisa cada página: si es una foto grande, la manda al OCR.

### Cómo se reconoce una cédula

| Lo que aparece | Qué se decide | Por qué |
|---|---|---|
| `1.900.000.101` | lista | 10 dígitos que empiezan por 1: los números nuevos (NUIP) arrancan en 1.000.000.000 ([Resolución 3571 de 2003](https://cancilleria.gov.co/sites/default/files/Normograma/docs/resolucion_registraduria_3571_2003.htm)) |
| `45.000.503` | lista | las cédulas anteriores son más cortas; se aceptan de 6 a 8 dígitos |
| `3000000003` | revisión | 10 dígitos que empiezan por 3: es un celular |
| `190000050` | revisión | 9 dígitos: lo más probable es que a una de 10 le falte uno |
| `19OO000101` | revisión, con el número propuesto | hay letras O donde van ceros |

El mapa técnico hablaba de "6 a 10 dígitos". Con esa sola regla, los celulares se colarían como cédulas.

### Lo dudoso no se cuela, y nada se pierde

Un dígito mal leído no es un dato incompleto: es la cédula de otra persona. Todo lo dudoso va a `revision.csv` con el motivo, el texto original y el lugar exacto. También van ahí los archivos que no se pudieron abrir, para que ninguno se pierda en silencio.

### La planilla escrita a mano

En una hoja impresa, lo que está a la misma altura es de la misma persona. A mano no: el nombre ocupa dos líneas, la cédula queda más abajo, el celular se pega a la cédula. Lo único que aparece una sola vez por persona es la cédula, así que `tabla.py` la usa de **ancla** y le une los nombres que tenga más cerca.

También pasa que mucha gente hace el **1 inicial como un 7**. Una cédula de 10 dígitos no puede empezar por 7, así que se propone el 1 y una persona lo confirma. Una de 8 dígitos sí puede, y esa no se toca.

### Por qué todas las fotos pasan por revisión

El OCR da un porcentaje de confianza, y lo natural sería aceptar solo los altos. Se midió si eso alcanzaba (24 de diciembre de 2026):

| Prueba | Cédulas exactas | Pasaron todos los filtros | De esas, equivocadas |
|---|---|---|---|
| 180 cédulas impresas, 12 tipos de letra | 180 (100 %) | 177 | 0 |
| 420 cédulas inventadas con dígitos manuscritos | 240 (57 %) | 114 | 6 |
| 64 cédulas de una planilla real llenada a mano | 48 (75 %) | 20 | 1 |

En la planilla real, 36 de 70 nombres salieron casi iguales (al menos 90 % de parecido) y 15 exactos.

Con letra a mano el OCR se equivoca *estando seguro*, así que la confianza no basta y por defecto todo lo que viene de una imagen lo confirma una persona. Límites de la prueba: los dígitos inventados salen de MNIST (letra de Estados Unidos), y en la planilla real la respuesta correcta se obtuvo leyendo 8 de sus 29 páginas a ojo, sin una lista oficial. La planilla no está en el repositorio porque trae datos de personas.

### Quién lee la letra a mano

La letra a mano la lee Claude ([decisión 0007](../docs/decisiones/0007-claude-lee-los-manuscritos.md)). Un OCR mira cada número por separado; Claude puede mirar la hoja completa y fijarse en cómo escribe esa persona. Si en todos los renglones el 7 lleva raya, un trazo sin raya es un 1.

Como también se equivoca, cada hoja se lee dos veces por separado, igual que dos personas copiando la misma lista sin verse. Donde queda una duda hay una tercera lectura, que tampoco conoce lo que dijeron las otras.

```
carpeta de un líder -> preparar -> lectura 1 -+
                                   lectura 2 -+-> cruzar -> cedulas.csv
                                   (dudas) 3 -+          -> revision.csv
```

Una cédula sale lista solo si dos lecturas seguras escribieron lo mismo, la última no dejó dudas y el número cumple las reglas. Dos lecturas iguales **no prueban** que esté bien, porque las hace el mismo modelo y puede fallar igual dos veces. Por eso la precisión se mide contra respuestas escritas por una persona: en las primeras 23 cédulas, Claude acertó 23 y el OCR local 12.

## La práctica

### Las entregas de los líderes

Un líder entrega hoy unos registros, mañana otros y en un mes muchos más. Es como una ventanilla: los papeles se dejan en `Por leer` y adentro se archivan por campaña, persona y fecha (decisiones [0008](../docs/decisiones/0008-archivo-de-entregas.md) y [0018](../docs/decisiones/0018-listados-por-campana.md)).

La campaña va primero porque un mismo líder puede traer un listado para un edil y otro para un gobernador. Si Marta entrega a Ana Ruiz en los dos, Ana cuenta en los dos: son elecciones distintas. Dentro de cada uno sí se buscan repetidas.

Si la misma hoja trae gente para los dos, se deja en la carpeta de uno solo. Después de enviarla, en la plataforma se asigna al otro desde **Documentos**. Así no se lee dos veces.

```
Listados/
  Por leer/                  aquí se ponen los archivos
    Edil - Eva Gil/          la campaña: cargo y candidato
      Marta Gómez/           los de la líder
        Pedro Ruiz/          los de su sublíder
    Gobernación - Leo Paz/
      Marta Gómez/           la misma líder, otro listado
  Edil - Eva Gil/
    entregas.csv             qué archivo llegó, cuándo y de quién
    Marta Gómez/
      2026-12-24/            una entrega: originales/, cedulas.csv, mal_escritas.csv, revision.csv, informe.html
      2027-01-25/
      acumulado.csv          sus cédulas sin repetir, con la fecha de la primera vez
      Pedro Ruiz/2026-12-24/
  Gobernación - Leo Paz/     lo mismo, aparte
```

Antes de abrirle carpeta a alguien se busca entre los líderes y sublíderes que ya entregaron, incluidos los que solo aparecen escritos en las hojas. Si `Marta Gomes` se parece a `Marta Gómez`, no se archiva: el programa pregunta si es la misma persona ([decisión 0019](../docs/decisiones/0019-buscar-al-lider-antes-de-crearlo.md)). Si es la misma, se corrige el nombre de la carpeta en `Por leer`. Si es otra, se repite `recibir` con `--nuevo "Marta Gomes"`.

Dos personas pueden llamarse igual. Para distinguirlas, la carpeta puede llevar al final el código que da la plataforma: `Marta Gómez L-0042`. Es opcional. Con el código, el programa ya no se guía por el nombre, y al enviar busca exactamente a esa persona.

Un sublíder puede tener sus propios sublíderes, con los niveles que hagan falta: `Marta Gómez/Pedro Ruiz/Sara León/`. Los grupos no son carpetas: son opcionales y se asignan en la plataforma. Una carpeta con el nombre de un grupo se tomaría como un líder.

Cada campaña se crea una vez, con el cargo (Edil, Concejo, Alcaldía, Asamblea o Gobernación) y el candidato:

```powershell
python -m extractor.entregas campana "C:\ruta\Listados" "Edil - Eva Gil"
```

Si un líder, un sublíder o una cédula aparece en dos campañas para el mismo cargo, el programa imprime `ALERTA ROJA` y escribe el detalle en `Listados/alertas.html`. No es lógico apoyar a dos candidatos para la misma elección. Los líderes se comparan apenas llega el archivo; las cédulas, al cerrar la entrega. Es solo para quien administra: el informe de cada campaña no lo menciona, porque mostraría datos del rival. Se revisa cuando se quiera con `python -m extractor.alertas "C:\ruta\Listados"`.

Hay una campaña sin cargo: `Demostración`. Sirve para mostrar la plataforma y escoger el cargo en vivo. No activa la alerta roja, porque no compite con nadie. Para prepararla, se crea en la plataforma con ese nombre, se envían las entregas y después se cambia la ficha cuantas veces se quiera.

Lo que llegue sin una campaña creada se queda en `Por leer` y el programa lo dice. No adivina para quién es.

A veces llega de nuevo una hoja ya entregada. Si es el mismo archivo, ni se lee. Si es otra foto de la misma hoja, el archivo cambia pero las personas no: cuando casi todas sus cédulas ya estaban juntas en otra hoja, es la misma ([decisión 0009](../docs/decisiones/0009-hojas-y-registros-repetidos.md)). Ejemplo, con 15 personas por hoja:

| Entrega | Llega | Cuenta | En `repetidas.csv` |
|---|---|---|---|
| Lunes | 10 hojas, 150 registros | 150 | 0 |
| Martes | 5 hojas, 2 de ellas del lunes | 45 | 30 |

El acumulado queda en 195, no en 225. Eso se explica en el `informe.html` de cada entrega, que se abre con doble clic: cuántos registros presentó, qué se restó y por qué, y qué pasó con cada uno ([decisión 0010](../docs/decisiones/0010-explicar-cada-registro.md)). Trae nombres y cédulas, así que se cuida igual que los listados.

Una cédula puede salir mal por dos razones que no se tratan igual ([decisión 0011](../docs/decisiones/0011-cedulas-mal-escritas.md)):

- **No la leímos bien:** un dígito borroso o dos lecturas distintas. Va a `revision.csv` y se aclara mirando la hoja.
- **La escribieron mal:** en el papel hay 9 dígitos y se leen perfecto. Va a `mal_escritas.csv` tal como está, para que la valide la Registraduría. No se corrige ni se adivina.

Se le pide a Claude Code, dentro del proyecto: *"lee lo nuevo"*. Los pasos están en `.claude/skills/leer-listados/SKILL.md`, y las reglas para leer, en `src/extractor/instrucciones_lectura.md`. Lo que ya es texto (Word, Excel, PDF digital) se extrae sin que Claude lo lea.

`Listados` tiene datos reales: va fuera del repositorio.

### Llevar una entrega a la plataforma

Los CSV se quedan en la carpeta. Para ver esos registros en la web hay que enviarlos al backend, que debe estar encendido en este mismo computador:

```powershell
python -m extractor.enviar "C:\ruta\Listados" "C:\ruta\Listados\Edil - Eva Gil\Marta Gómez\2026-12-24"
```

- Pide tu usuario y tu contraseña de la plataforma. La contraseña no se ve mientras la escribes ni queda guardada. Sirve el usuario del administrador o el de un asistente administrativo con esa campaña asignada.
- La campaña sale de la carpeta. La primera vez, en la plataforma debe llamarse igual. Así un listado no termina en otra por escribir mal un nombre.
- Después de ese primer envío queda anotado cuál es en `campana.json`. Si allá cambian la ficha y con ella el nombre, los envíos siguen llegando a la misma campaña, con un aviso.
- Sube cada archivo original y, amarrados a él, los registros que se leyeron ([decisión 0015](../docs/decisiones/0015-de-la-lectura-a-la-campana.md)).
- Si el líder o un sublíder no existe, se detiene y dice cuál falta. Un nombre mal leído no debe volverse un líder nuevo sin que nadie lo note. Con `--crear` los crea.
- Si alguien se parece a un líder que ya está, la plataforma pregunta y no lo crea. Si es la misma persona, se corrige la carpeta. Si es otra, se registra en la plataforma confirmando que lo es, y se repite el envío.
- Se puede repetir: antes de subir pregunta qué hay, así que no duplica y sigue donde quedó si algo se cortó.
- Las entregas de una persona se envían en orden de fecha.
- Por ahora solo envía a `127.0.0.1`: sin HTTPS, la contraseña y los datos viajarían legibles por la red.

**Las imágenes de las hojas sí llegan a Claude**, o sea a los servidores de Anthropic. Úsalo solo con listados que tengas autorización para tratar.

### El extractor local

Sirve para listados impresos y digitales, y no envía nada a internet.

En PowerShell, dentro de `extractor/`:

```powershell
py -3.13 -m venv .venv               # un Python aparte, solo para este proyecto
.venv\Scripts\Activate.ps1           # entrar en él
pip install -e ".[dev]"              # instalar el extractor y sus herramientas
python -m extractor samples/listados salida
```

- Si PowerShell bloquea `Activate.ps1`, ejecuta antes `Set-ExecutionPolicy -Scope Process RemoteSigned`. Solo aplica a esa ventana.
- Si aparece un error de DLL con `onnxruntime`, falta el [Visual C++ Redistributable](https://learn.microsoft.com/cpp/windows/latest-supported-vc-redist) de Microsoft.

Para usarlo con tus archivos, ponlos en `entrada/` y corre `python -m extractor entrada salida`. Git ignora `entrada/`, `salida/` y los CSV, para que nunca se suban datos reales.

- **Líder:** sale de la columna "Líder"; si no hay, del renglón `Líder: ...`; si tampoco, del nombre de la subcarpeta (`entrada/Marta Gómez/lista.pdf`).
- **Cada corrida crea su propia carpeta** en `salida/`, así no se pisa una revisión que ya empezaste.
- **`--confiar-ocr`** deja pasar lo leído de imágenes cuando la confianza es muy alta. Úsalo solo con listados impresos a máquina.

### Comparar lectores

El lector de imágenes es una pieza que se puede cambiar: en `ocr.py` está el "enchufe" (`LectorImagen`) y todo lo demás sigue igual. Para saber cuál lee mejor se usan las mismas hojas y las mismas respuestas:

```powershell
# 1. Crea una página para escribir las cédulas correctas mirando la hoja
python -m extractor.respuestas planilla.pdf --paginas 1,4,6
# 2. Ábrela con doble clic, llénala y descarga respuestas.csv
# 3. Compara
python -m extractor.comparar planilla.pdf respuestas.csv --lectores local
```

Para medir también a Claude se agrega `--lectores local,claude`. **Ese lector envía las hojas a los servidores de Anthropic y cobra por hoja**; el local no envía nada. El extractor normal no lo usa: solo aparece cuando se pide en esta comparación. Antes hay que guardar la clave una vez:

```powershell
pip install -e ".[nube]"
python -m extractor.clave
```

La clave queda en el Administrador de credenciales de Windows, no en un archivo. Así no se puede subir a GitHub por accidente. Con `--borrar` se quita.

Las respuestas las escribe una persona con las casillas vacías. Si vinieran llenas con lo que leyó un programa, ese programa saldría favorecido: sería como calificar un examen con las respuestas de uno de los alumnos.

El dato que más importa no es solo cuántas salen exactas, sino cuántas salen **equivocadas pero parecen correctas**: esas son las que podrían terminar siendo otra persona.

### Qué hay en cada archivo

| Archivo | Qué hace |
|---|---|
| `modelos.py` | Los datos que viajan: `Celda`, `Fila`, `Registro` |
| `lectores.py` | El router y un lector por formato |
| `ocr.py` | De imagen a filas: endereza la foto y rearma los renglones |
| `tabla.py` | Une cada nombre con su cédula en las planillas a mano |
| `reglas.py` | Qué es una cédula, un nombre, un líder, y qué es dudoso |
| `comparar.py`, `respuestas.py` | Miden qué lector acierta más |
| `entregas.py` | Archiva cada entrega por líder, sublíder y fecha, y arma el acumulado |
| `repetidas.py` | Reconoce las hojas y los registros que esa persona ya había entregado |
| `informe.py`, `informe_plantilla.html` | El informe que explica cada entrega |
| `enviar.py` | Lleva una entrega cerrada a la plataforma |
| `lote.py`, `instrucciones_lectura.md` | El lote de un líder: prepara las hojas y cruza las lecturas de Claude |
| `lector_claude.py`, `clave.py` | El lector de Claude y dónde se guarda su clave |
| `proceso.py` | Une todo y escribe los CSV |

Para aprenderlo, empieza por `reglas.py` junto con `tests/test_reglas.py`: cada prueba es un ejemplo. Las pruebas se corren con `pytest`.

### Lo que todavía no hace

- No vigila la carpeta: se corre a mano. En Google Cloud eso lo hará el aviso que manda Cloud Storage cuando llega un archivo.
- No lee `.doc`, `.xls` ni `.heic` (fotos de iPhone): los reporta en revisión.
- No endereza hojas escaneadas de cabeza: hay que girarlas antes.
- No quita duplicados: eso es de la etapa 3, que sí ve todos los listados juntos.
