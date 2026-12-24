"""De una imagen a filas de texto.

`LectorImagen` es el "enchufe": hoy se conecta RapidOCR, que corre en tu computador y no le manda
los datos a nadie. Para conectar otro hay dos caminos, según lo que devuelva:

- `LectorPorTextos`: textos sueltos con su posición (OCR clásico). Aquí se rearman los renglones.
- `LectorDeTablas`: la lista de personas ya armada (un modelo que entiende la hoja completa).

En los dos casos salen filas, así que las reglas y la revisión no cambian.
"""

import math
from abc import ABC, abstractmethod
from dataclasses import dataclass
from functools import cache
from statistics import median

import numpy as np
from PIL import Image, ImageOps

from .modelos import Celda, Fila
from .tabla import rearmar_tabla

Punto = tuple[float, float]
Texto = tuple[list[Punto], str, float]  # (las 4 esquinas, lo que dice, confianza)


@dataclass
class Hoja:
    """Lo que entiende de una hoja un lector que devuelve la tabla armada."""

    personas: list[tuple[str, str]]  # (nombre, cédula), tal como están escritos
    lider: str = ""


class ErrorDeLector(Exception):
    """El lector no pudo leer. El mensaje se le muestra a la persona, sin datos de la hoja."""


class LectorImagen(ABC):
    gastado_usd = 0.0  # los que cobran por hoja van sumando aquí

    @abstractmethod
    def leer_filas(self, imagen: Image.Image, lugar: str) -> list[Fila]: ...


class LectorPorTextos(LectorImagen):
    @abstractmethod
    def leer(self, imagen: Image.Image) -> list[Texto]: ...

    def leer_filas(self, imagen: Image.Image, lugar: str) -> list[Fila]:
        return agrupar_en_filas(self.leer(imagen), lugar)


class LectorDeTablas(LectorImagen):
    @abstractmethod
    def leer_tabla(self, imagen: Image.Image) -> Hoja: ...

    def leer_filas(self, imagen: Image.Image, lugar: str) -> list[Fila]:
        hoja = self.leer_tabla(imagen)
        prefijo = f"{lugar}, " if lugar else ""
        # Se escriben como una planilla cualquiera, para que pasen por las mismas reglas.
        filas = [
            Fila([Celda("Líder:"), Celda(hoja.lider)], "", True, sobre_titulos=True),
            Fila([Celda("Nombre"), Celda("Cédula")], "", True),
        ]
        for n, (nombre, cedula) in enumerate(hoja.personas, 1):
            celdas = [Celda(nombre), Celda(cedula)]
            filas.append(Fila(celdas, f"{prefijo}persona {n}", True, sin_confianza=True))
        return filas


class OcrLocal(LectorPorTextos):
    def leer(self, imagen: Image.Image) -> list[Texto]:
        # use_cls=False: ese paso decide si un texto está de cabeza, y con números a mano se
        # equivoca: volteaba "1045" y leía "ShOL".
        bgr = np.asarray(imagen)[:, :, ::-1]  # RapidOCR espera BGR
        resultado = _rapidocr()(bgr, use_cls=False)
        if resultado.boxes is None:
            return []
        return [
            ([(float(x), float(y)) for x, y in caja], texto, float(confianza))
            for caja, texto, confianza in zip(
                resultado.boxes, resultado.txts, resultado.scores, strict=True
            )
        ]


@cache
def _rapidocr():
    # Se importa aquí adentro porque cargar los modelos tarda: si la carpeta solo trae
    # archivos de Word, no hay por qué pagar esa espera.
    from rapidocr import RapidOCR

    return RapidOCR(params={"Global.log_level": "error"})


def leer_imagen(imagen: Image.Image, motor: LectorImagen, lugar: str = "") -> list[Fila]:
    # La foto del celular guarda "estoy girada" en una etiqueta EXIF: hay que aplicarla.
    imagen = ImageOps.exif_transpose(imagen).convert("RGB")
    return motor.leer_filas(imagen, lugar)


def agrupar_en_filas(textos: list[Texto], lugar: str = "") -> list[Fila]:
    """El OCR devuelve textos sueltos con su posición. Aquí se vuelven a armar los renglones."""
    if not textos:
        return []

    # Si la foto quedó torcida, se endereza con la inclinación típica de los textos.
    angulo = median(math.atan2(c[1][1] - c[0][1], c[1][0] - c[0][0]) for c, _, _ in textos)
    cos, sen = math.cos(-angulo), math.sin(-angulo)

    piezas = []
    for caja, texto, confianza in textos:
        xs = [x * cos - y * sen for x, y in caja]
        ys = [x * sen + y * cos for x, y in caja]
        celda = Celda(texto.strip(), confianza, min(xs), max(xs), sum(ys) / 4)
        piezas.append((sum(ys) / 4, max(ys) - min(ys), celda))
    piezas.sort(key=lambda p: p[0])

    tolerancia = median(alto for _, alto, _ in piezas) / 2
    renglones: list[list[tuple[float, float, Celda]]] = []
    for pieza in piezas:
        if renglones and pieza[0] - median(p[0] for p in renglones[-1]) <= tolerancia:
            renglones[-1].append(pieza)
        else:
            renglones.append([pieza])

    prefijo = f"{lugar}, " if lugar else ""
    filas = [Fila(sorted((p[2] for p in r), key=lambda c: c.x0), "", True) for r in renglones]
    filas = rearmar_tabla(filas)
    for n, fila in enumerate(filas, 1):
        fila.ubicacion = f"{prefijo}renglón {n}"
    return filas
