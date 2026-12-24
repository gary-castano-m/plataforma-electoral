"""Rearma los renglones de una planilla llenada a mano.

Agrupar por altura funciona con texto impreso, pero a mano la gente escribe el nombre en dos
líneas, o la cédula más abajo que el nombre. Lo único que hay exactamente una vez por persona
es la cédula, así que cada cédula hace de ancla y lo demás se une a la más cercana.
"""

import re
from statistics import median

from .modelos import Celda, Fila
from .reglas import CONFUNDIBLES, buscar_columnas, columna_de

NOMBRE_Y_NUMERO = re.compile(r"^(.*?[^\W\d_]{2}\S*?)[\s/|]*(?<!\d)(\d[\d.,]{5,}/?)$")
CEDULA_Y_CELULAR = re.compile(r"^(1\d{9}|\d{7,8})(3\d{9})$")
PARECE_NUMERO = re.compile(rf"[\d{CONFUNDIBLES}.,\s]{{5,}}")


def rearmar_tabla(filas: list[Fila]) -> list[Fila]:
    n = next((i for i, f in enumerate(filas) if buscar_columnas(f)), None)
    if n is None:
        return filas
    titulos = filas[n].celdas
    columnas_cedula = buscar_columnas(filas[n])["cedula"]
    for fila in filas[:n]:
        fila.sobre_titulos = True

    piezas = [p for f in filas[n + 1 :] for c in f.celdas for p in _separar(c)]
    anclas = sorted(
        (p for p in piezas if columna_de(p, titulos) in columnas_cedula and _parece_numero(p)),
        key=lambda c: c.y,
    )
    if len(anclas) < 2:
        return filas
    alto = median(b.y - a.y for a, b in zip(anclas, anclas[1:], strict=False))
    grupos: list[list[Celda]] = [[a] for a in anclas]
    sueltas: list[Celda] = []
    for pieza in piezas:
        if any(pieza is a for a in anclas):
            continue
        cercana = min(range(len(anclas)), key=lambda i: abs(anclas[i].y - pieza.y))
        cerca = abs(anclas[cercana].y - pieza.y) <= alto * 0.6
        (grupos[cercana] if cerca else sueltas).append(pieza)

    # Lo que quedó lejos de toda cédula no se bota: puede ser alguien sin cédula escrita.
    for pieza in sorted(sueltas, key=lambda c: c.y):
        for grupo in grupos[len(anclas) :]:
            if abs(grupo[0].y - pieza.y) <= alto * 0.6:
                grupo.append(pieza)
                break
        else:
            grupos.append([pieza])

    grupos.sort(key=lambda g: g[0].y)
    # Dentro del renglón se lee por líneas: primero lo de arriba y después lo de abajo.
    return filas[: n + 1] + [Fila(_en_orden(g, alto), "", True) for g in grupos]


def _parece_numero(celda: Celda) -> bool:
    digitos = sum(c.isdigit() for c in celda.texto)
    return digitos >= 4 or bool(digitos >= 2 and PARECE_NUMERO.fullmatch(celda.texto))


def _en_orden(grupo: list[Celda], alto: float) -> list[Celda]:
    grupo = sorted(grupo, key=lambda c: c.y)
    lineas: list[list[Celda]] = []
    for celda in grupo:
        if lineas and celda.y - lineas[-1][0].y <= alto * 0.25:
            lineas[-1].append(celda)
        else:
            lineas.append([celda])
    return [c for linea in lineas for c in sorted(linea, key=lambda c: c.x0)]


def _separar(celda: Celda) -> list[Celda]:
    """El OCR a veces pega dos casillas vecinas: "ANA RUIZ 1900000101"."""
    m = NOMBRE_Y_NUMERO.match(celda.texto) or CEDULA_Y_CELULAR.match(celda.texto)
    if not m:
        return [celda]
    corte = celda.x0 + (celda.x1 - celda.x0) * m.start(2) / len(celda.texto)
    izquierda = Celda(m.group(1).strip(" /|"), celda.confianza, celda.x0, corte, celda.y)
    derecha = Celda(m.group(2).strip(" /"), celda.confianza, corte, celda.x1, celda.y)
    return [
        izquierda,
        *_separar(derecha),
    ]  # pueden venir pegadas las tres: nombre, cédula y celular
