# Validador

Etapa 4 del proceso: preguntarle a la Registraduría dónde vota cada persona. El programa prepara la consulta y **una persona resuelve el captcha**.

## El concepto

Un captcha existe para comprobar que hay una persona. Por eso el trabajo se reparte así:

| Quién | Qué hace |
|---|---|
| Programa | Pide a la plataforma la siguiente cédula, abre la página en Chrome y escribe el número |
| Persona | Resuelve el captcha y pulsa **Consultar** |
| Programa | Lee la respuesta, la guarda, la compara con la hoja y pasa a la siguiente |

El programa no resuelve ni evita el captcha, y no disimula que el navegador lo abrió un programa. Si la página bloquea o cambia, **para y avisa**; no insiste.

### Qué se puede comparar

Según las guías de prensa de 2026, la consulta muestra departamento, municipio, puesto, dirección y mesa. **No mencionan el nombre de la persona**, así que lo que se compara es el puesto que dice la hoja.

Eso importa por esto: si `1900000101` se leyó como `1900000107`, la consulta puede encontrar a *otra persona* y contestar con normalidad. Un puesto distinto al de la hoja es la señal de que algo no cuadra. Si la hoja no trae puesto, no hay cómo notarlo.

### Qué pasa con cada respuesta

| Respuesta | Cómo queda |
|---|---|
| Vota en el territorio de la campaña y nadie más la entregó | `VALIDADO`, verde |
| Vota en el territorio, pero la trajeron varios líderes | Sigue amarilla o roja, y dice dónde vota |
| Vota en otra parte | `FUERA_DEL_TERRITORIO`: no cuenta y se explica |
| No está en el censo | `FUERA_DEL_CENSO`: no cuenta y se explica |

El territorio depende del cargo: edil, su localidad; concejo y alcaldía, el municipio; asamblea y gobernación, el departamento.

Todo lo consultado antes del 30 de septiembre de 2027 queda como **provisional**. La gente puede cambiar de puesto hasta el 31 de agosto, pero esos cambios [entran al censo definitivo el 30 de septiembre](https://www.registraduria.gov.co/Registraduria-Nacional-fijo-el-calendario-electoral-para-las-elecciones.html). Desde ese día, la plataforma vuelve a pedir todas las consultas. Si el calendario cambia, se ajusta con la variable `CENSO_DEFINITIVO_DESDE`.

## La práctica: un ensayo

El ensayo abre una página inventada en tu propio computador. No toca la de la Registraduría.

1. **Enciende la plataforma.** Abre una terminal en `backend/` y sigue su [README](../backend/README.md). Déjala abierta.
2. **Crea la campaña.** En <http://localhost:8090>, ejecuta **Entrar** con tu usuario, crea una llamada `Campaña de ensayo` (el nombre debe tener la palabra "ensayo") y copia su `id`.
3. **Dile a qué aspira.** En `PUT /api/campanas/{campanaId}/territorio`: cargo `ALCALDIA`, departamento `Bolívar`, municipio `Cartagena`.
4. **Crea un líder** y registra cuatro apoyos con origen `DIGITACION` y estas cédulas: `1900000101`, `1900000108`, `1900000109` y `1900000110`.
5. **Instala el validador.** En otra terminal, dentro de `validador/`:

   ```powershell
   py -3.13 -m venv .venv
   .venv\Scripts\python -m pip install -e .
   ```

   Usa el Chrome o el Edge que ya tienes; no descarga otro navegador.
6. **Empieza:**

   ```powershell
   .venv\Scripts\python -m validador --ensayo --campana "Campaña de ensayo"
   ```

   Escribe tu usuario y tu contraseña de la plataforma. Cada consulta queda a nombre de quien entró.

7. **En el navegador**, marca la casilla y pulsa **Consultar**. Repite con cada una. En la última, la terminal te pregunta si de verdad no está en el censo: escribe `s`.

Debes ver:

| Cédula termina en | Resultado |
|---|---|
| 1 | Vota en Cartagena: validada |
| 8 | Vota en Turbaco: fuera del territorio |
| 9 | Vota en Bogotá: fuera del territorio |
| 0 | No está en el censo |

Para parar, cierra el navegador. Lo ya consultado queda guardado.

## La página oficial

Con `--oficial` en lugar de `--ensayo` se abre la de la Registraduría. **Todavía no se ha probado ahí:** el programa reconoce los títulos que vería una persona, pero si la página los presenta de otra forma, va a parar y habrá que ajustarlo.

Antes de usarla con datos de personas, un abogado debe revisar los puntos de la [decisión 0016](../docs/decisiones/0016-validacion-con-una-persona-en-el-captcha.md).

## Pruebas

```powershell
.venv\Scripts\python -m pip install -e ".[dev]"
.venv\Scripts\python -m pytest
```

Abren un navegador de verdad sin mostrarlo, contra la página inventada.
