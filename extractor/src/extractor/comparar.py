"""Compara lectores de imágenes sobre las mismas hojas, contra las respuestas correctas.

    python -m extractor.comparar planilla.pdf respuestas.csv --lectores local

Las respuestas salen de la página que crea `python -m extractor.respuestas`. Solo imprime
totales: nunca nombres ni cédulas.
"""

import argparse
import csv
import time
from collections.abc import Callable
from dataclasses import dataclass
from difflib import SequenceMatcher
from pathlib import Path

from PIL import Image

from .lectores import paginas_como_imagenes
from .modelos import Registro
from .ocr import ErrorDeLector, LectorImagen, OcrLocal, leer_imagen
from .reglas import Interprete, normalizar, revisar_cedula


def _claude() -> LectorImagen:
    # Se importa aquí para que "local" funcione sin instalar lo de la nube.
    from .lector_claude import LectorClaude

    return LectorClaude()


# Para comparar otro lector: se crea su clase (ver ocr.py) y se agrega aquí.
# "claude" envía las hojas a Anthropic; "local" no envía nada.
LECTORES: dict[str, Callable[[], LectorImagen]] = {"local": OcrLocal, "claude": _claude}


@dataclass
class Respuesta:
    pagina: int
    cedula: str
    nombre: str = ""


@dataclass
class Puntaje:
    cedulas: int = 0
    exactas: int = 0
    # La peor falla: un número equivocado que tiene forma de cédula puede ser otra persona.
    equivocadas_creibles: int = 0
    equivocadas_evidentes: int = 0
    sin_leer: int = 0
    nombres: int = 0
    nombres_parecidos: int = 0
    sobrantes: int = 0
    segundos: float = 0.0
    dolares: float = 0.0


def leer_respuestas(ruta: Path) -> list[Respuesta]:
    with ruta.open(encoding="utf-8-sig", newline="") as f:
        filas = list(csv.DictReader(f, delimiter=";"))
    return [Respuesta(int(f["pagina"]), f["cedula"].strip(), f["nombre"].strip()) for f in filas]


def parecido(a: str, b: str) -> float:
    a, b = normalizar(a).replace(" ", ""), normalizar(b).replace(" ", "")
    return SequenceMatcher(None, a, b, autojunk=False).ratio() if a and b else 0.0


def calificar(respuestas: list[Respuesta], registros: list[Registro], puntaje: Puntaje) -> None:
    """Suma al puntaje lo de una página."""
    pares = []
    for i, r in enumerate(respuestas):
        for j, leido in enumerate(registros):
            valor = parecido(r.cedula, leido.cedula) + parecido(r.nombre, leido.nombre)
            pares.append((valor, -abs(i - j), i, j))
    # Primero se unen las parejas más parecidas; en empate, las que están a la misma altura.
    pareja: dict[int, Registro] = {}
    usados: set[int] = set()
    for valor, _, i, j in sorted(pares, reverse=True):
        if valor >= 0.5 and i not in pareja and j not in usados:
            pareja[i] = registros[j]
            usados.add(j)
    puntaje.sobrantes += len(registros) - len(usados)

    for i, r in enumerate(respuestas):
        leido = pareja.get(i, Registro())
        if r.cedula:
            puntaje.cedulas += 1
            if leido.cedula == r.cedula:
                puntaje.exactas += 1
            elif not leido.cedula:
                puntaje.sin_leer += 1
            elif revisar_cedula(leido.cedula) is None:
                puntaje.equivocadas_creibles += 1
            else:
                puntaje.equivocadas_evidentes += 1
        if r.nombre:
            puntaje.nombres += 1
            puntaje.nombres_parecidos += parecido(r.nombre, leido.nombre) >= 0.9


def medir(
    lector: LectorImagen, imagenes: dict[int, Image.Image], respuestas: list[Respuesta]
) -> Puntaje:
    puntaje = Puntaje()
    for pagina, imagen in imagenes.items():
        inicio = time.perf_counter()
        filas = leer_imagen(imagen, lector, f"página {pagina}")
        puntaje.segundos += time.perf_counter() - inicio
        registros = Interprete("comparación").interpretar(filas)
        calificar([r for r in respuestas if r.pagina == pagina], registros, puntaje)
    puntaje.dolares = lector.gastado_usd
    return puntaje


def mostrar(nombre: str, p: Puntaje) -> str:
    def de(parte: int, total: int) -> str:
        return f"{parte} de {total} ({parte / total:.0%})" if total else "sin datos"

    return "\n".join(
        [
            f"{nombre}",
            f"  Cédulas exactas:                    {de(p.exactas, p.cedulas)}",
            f"  Equivocadas que parecen correctas:  {de(p.equivocadas_creibles, p.cedulas)}",
            f"  Equivocadas que se notan:           {de(p.equivocadas_evidentes, p.cedulas)}",
            f"  Sin leer:                           {de(p.sin_leer, p.cedulas)}",
            f"  Nombres casi iguales:               {de(p.nombres_parecidos, p.nombres)}",
            f"  Registros de más:                   {p.sobrantes}",
            f"  Tiempo:                             {p.segundos:.0f} s",
            f"  Costo:                              US${p.dolares:.2f}",
        ]
    )


def main() -> None:
    parser = argparse.ArgumentParser(prog="extractor.comparar", description=__doc__)
    parser.add_argument("pdf", type=Path)
    parser.add_argument("respuestas", type=Path)
    parser.add_argument("--lectores", default="local", help=f"entre: {', '.join(LECTORES)}")
    args = parser.parse_args()
    nombres = args.lectores.split(",")
    if desconocidos := [n for n in nombres if n not in LECTORES]:
        parser.error(f"no conozco el lector {desconocidos[0]}; hay: {', '.join(LECTORES)}")

    respuestas = leer_respuestas(args.respuestas)
    if not respuestas:
        parser.error("el archivo de respuestas está vacío")
    imagenes = paginas_como_imagenes(args.pdf, sorted({r.pagina for r in respuestas}))
    for nombre in nombres:
        try:
            print(mostrar(nombre, medir(LECTORES[nombre](), imagenes, respuestas)))
        except ErrorDeLector as error:
            print(f"{nombre}\n  No se pudo medir: {error}")


if __name__ == "__main__":
    main()
