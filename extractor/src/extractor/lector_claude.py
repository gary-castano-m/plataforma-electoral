"""Lector que le muestra la hoja a Claude por su API.

OJO: la imagen sale del computador y viaja a los servidores de Anthropic. Por eso este lector
solo está en `extractor.comparar`, cuando se pide con `--lectores claude`; el extractor normal
sigue trabajando sin internet.
"""

import base64
import io
import math

import anthropic
from PIL import Image
from pydantic import BaseModel, ValidationError

from .clave import leer_clave
from .ocr import ErrorDeLector, Hoja, LectorDeTablas

MODELO = "claude-opus-5-6"
# Dólares por token: https://platform.claude.com/docs/en/about-claude/pricing (2026-12-24)
PRECIO_ENTRADA = 4 / 1_000_000
PRECIO_SALIDA = 20 / 1_000_000

# Claude parte la imagen en cuadros de 28 px y encoge la que pase de estos límites.
CUADRO = 28
LADO_MAXIMO = 2576
CUADROS_MAXIMOS = 4784

INSTRUCCIONES = """\
Esta es una hoja de un listado de personas en Colombia, casi siempre escrita a mano. Transcribe \
cada persona de la tabla, de arriba hacia abajo.

- cedula: los dígitos tal como están escritos, sin puntos ni espacios. Suele tener entre 6 y 8 \
dígitos, o 10 que empiezan por 1. Es solo una pista: si en la hoja hay otra cantidad, escribe la \
que hay. No completes ni corrijas el número.
- Si un dígito no se distingue, escribe ? en su lugar. Una persona va a revisar los dudosos, y \
para ella es mucho mejor un ? que un dígito adivinado, porque un número equivocado puede ser la \
cédula de otra persona.
- No confundas la cédula con el teléfono, que suele tener 10 dígitos y empezar por 3.
- nombre: nombres y apellidos, tal como están escritos.
- Si falta el nombre o la cédula, deja ese campo vacío. Salta los renglones vacíos.
- lider: el nombre del líder si aparece en el encabezado; si no, vacío.
"""


class Persona(BaseModel):
    nombre: str
    cedula: str


class Planilla(BaseModel):
    lider: str
    personas: list[Persona]


class LectorClaude(LectorDeTablas):
    def __init__(self, cliente: anthropic.Anthropic | None = None):
        if cliente is None:
            clave = leer_clave()
            if not clave:
                raise ErrorDeLector("Falta la clave de Claude: corre python -m extractor.clave")
            cliente = anthropic.Anthropic(api_key=clave)
        self.cliente = cliente

    def leer_tabla(self, imagen: Image.Image) -> Hoja:
        try:
            respuesta = self.cliente.messages.parse(
                model=MODELO,
                max_tokens=16000,
                output_config={"effort": "medium"},
                output_format=Planilla,
                messages=[
                    {
                        "role": "user",
                        "content": [
                            {
                                "type": "image",
                                "source": {
                                    "type": "base64",
                                    "media_type": "image/jpeg",
                                    "data": _a_jpeg(imagen),
                                },
                            },
                            {"type": "text", "text": INSTRUCCIONES},
                        ],
                    }
                ],
            )
        except ValidationError:
            # "from None": el error original trae pedazos de la respuesta, o sea datos personales.
            raise ErrorDeLector("Claude devolvió una respuesta incompleta.") from None
        except anthropic.AuthenticationError:
            raise ErrorDeLector("Claude ya no acepta la clave guardada.") from None
        except anthropic.APIStatusError as error:
            # Aquí llega, por ejemplo, el aviso de que se acabó el saldo.
            raise ErrorDeLector(f"Error {error.status_code} de Claude: {error.message}") from None
        except anthropic.APIConnectionError:
            raise ErrorDeLector("No pude conectarme con Claude.") from None

        uso = respuesta.usage
        self.gastado_usd += uso.input_tokens * PRECIO_ENTRADA + uso.output_tokens * PRECIO_SALIDA
        if respuesta.stop_reason != "end_turn" or respuesta.parsed_output is None:
            raise ErrorDeLector(f"Claude no terminó de leer la hoja ({respuesta.stop_reason}).")
        planilla = respuesta.parsed_output
        return Hoja([(p.nombre, p.cedula) for p in planilla.personas], planilla.lider)


def _a_jpeg(imagen: Image.Image) -> str:
    contenido = io.BytesIO()
    # Se encoge aquí, al tamaño más grande que Claude aprovecha, para no enviar bytes de sobra.
    imagen.resize(tamano_util(*imagen.size), Image.Resampling.LANCZOS).save(
        contenido, "JPEG", quality=92
    )
    return base64.b64encode(contenido.getvalue()).decode()


def tamano_util(ancho: int, alto: int) -> tuple[int, int]:
    escala = min(
        1.0, LADO_MAXIMO / max(ancho, alto), CUADRO * math.sqrt(CUADROS_MAXIMOS / (ancho * alto))
    )
    while True:
        w, h = max(1, int(ancho * escala)), max(1, int(alto * escala))
        if math.ceil(w / CUADRO) * math.ceil(h / CUADRO) <= CUADROS_MAXIMOS:
            return w, h
        escala *= 0.995
