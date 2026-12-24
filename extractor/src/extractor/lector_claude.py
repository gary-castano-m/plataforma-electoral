"""Lector que le muestra la hoja a Claude por su API.

OJO: la imagen sale del computador y viaja a los servidores de Anthropic. Por eso este lector
solo está en `extractor.comparar`, cuando se pide con `--lectores claude`; el extractor normal
sigue trabajando sin internet.
"""

import base64
import io
import math
from pathlib import Path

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

# Las mismas de la lectura por lotes (lote.py): así se mide el mismo método.
INSTRUCCIONES = (Path(__file__).parent / "instrucciones_lectura.md").read_text(encoding="utf-8")


class Persona(BaseModel):
    renglon: int
    nombre: str
    # nota va antes: primero se compara la letra y después se escribe el número.
    nota: str
    cedula: str
    duda: str


class Planilla(BaseModel):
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
        lider = next((p.nombre for p in planilla.personas if p.renglon == 0), "")
        return Hoja([(p.nombre, p.cedula) for p in planilla.personas if p.renglon > 0], lider)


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
