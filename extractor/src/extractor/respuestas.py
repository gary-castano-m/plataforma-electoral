"""Crea la página donde una persona escribe las cédulas correctas mirando la hoja.

    python -m extractor.respuestas planilla.pdf --paginas 1,4,6

Es un solo archivo HTML que se abre con doble clic. Todo queda en tu computador: no usa internet.
Las casillas salen vacías a propósito. Si trajeran el número de algún lector, uno tendería a
aceptarlo y ese lector saldría favorecido en la comparación.
"""

import argparse
import base64
import io
from html import escape
from pathlib import Path

from PIL import Image

from .lectores import paginas_como_imagenes

PLANTILLA = Path(__file__).with_name("respuestas.html")


def crear_pagina(imagenes: dict[int, Image.Image], renglones: int, titulo: str) -> str:
    hojas = "".join(_hoja(n, imagen, renglones) for n, imagen in imagenes.items())
    plantilla = PLANTILLA.read_text(encoding="utf-8")
    return plantilla.replace("{{TITULO}}", escape(titulo)).replace("{{HOJAS}}", hojas)


def _hoja(pagina: int, imagen: Image.Image, renglones: int) -> str:
    contenido = io.BytesIO()
    imagen.convert("RGB").save(contenido, "JPEG", quality=80)
    datos = base64.b64encode(contenido.getvalue()).decode()
    filas = "".join(
        f'<tr><th scope="row">{r}</th>'
        f'<td><input data-pagina="{pagina}" data-renglon="{r}" data-campo="cedula" '
        f'inputmode="numeric" autocomplete="off" aria-label="Cédula, renglón {r}"></td>'
        f'<td><input data-pagina="{pagina}" data-renglon="{r}" data-campo="nombre" '
        f'autocomplete="off" aria-label="Nombre, renglón {r}"></td></tr>'
        for r in range(1, renglones + 1)
    )
    return (
        f'<section><h2>Página {pagina}</h2><div class="hoja">'
        f'<div class="foto"><img alt="Página {pagina}" src="data:image/jpeg;base64,{datos}"></div>'
        f"<table><thead><tr><th>N°</th><th>Cédula</th><th>Nombre (opcional)</th></tr></thead>"
        f"<tbody>{filas}</tbody></table></div></section>"
    )


def leer_paginas(texto: str) -> list[int]:
    return sorted({int(n) for n in texto.split(",")})


def main() -> None:
    parser = argparse.ArgumentParser(prog="extractor.respuestas", description=__doc__)
    parser.add_argument("pdf", type=Path)
    parser.add_argument("--paginas", type=leer_paginas, required=True, help="por ejemplo 1,4,6")
    parser.add_argument("--renglones", type=int, default=10, help="personas por hoja")
    parser.add_argument("--salida", type=Path, default=Path("salida/respuestas.html"))
    args = parser.parse_args()

    imagenes = paginas_como_imagenes(args.pdf, args.paginas, resolucion=170)
    args.salida.parent.mkdir(parents=True, exist_ok=True)
    pagina = crear_pagina(imagenes, args.renglones, args.pdf.stem)
    args.salida.write_text(pagina, encoding="utf-8")
    print(f"Abre con doble clic: {args.salida.resolve()}")


if __name__ == "__main__":
    main()
