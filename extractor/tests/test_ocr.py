"""Prueba el armado de renglones con un OCR de mentira: rápido y siempre igual."""

import math

from PIL import Image

from extractor.ocr import leer_imagen
from extractor.reglas import Interprete


class MotorFalso:
    def __init__(self, textos, grados=0.0):
        self.textos, self.angulo = textos, math.radians(grados)

    def leer(self, imagen):
        def girar(x, y):
            c, s = math.cos(self.angulo), math.sin(self.angulo)
            return x * c - y * s, x * s + y * c

        return [
            ([girar(x, y), girar(x + a, y), girar(x + a, y + 30), girar(x, y + 30)], t, 0.999)
            for x, y, a, t in self.textos
        ]


PLANILLA = [
    (900, 100, 120, "CEDULA"),
    (100, 100, 120, "NOMBRE"),
    (1300, 100, 120, "CELULAR"),
    (100, 160, 400, "ANA RUIZ"),
    (900, 160, 250, "1.900.000.501"),
    (1300, 160, 200, "3000000001"),
    (100, 220, 400, "LUZ DIAZ"),
    (1300, 220, 200, "3000000002"),
]


def test_planilla_torcida_conserva_renglones_y_columnas():
    filas = leer_imagen(Image.new("RGB", (10, 10)), MotorFalso(PLANILLA, grados=4))
    ana, luz = Interprete("foto.jpg", confiar_ocr=True).interpretar(filas)
    assert (ana.nombre, ana.cedula, ana.dudoso) == ("ANA RUIZ", "1900000501", False)
    assert (luz.nombre, luz.cedula, luz.dudoso) == ("LUZ DIAZ", "", True)


def test_por_defecto_todo_lo_de_imagen_va_a_revision_con_el_numero_propuesto():
    filas = leer_imagen(Image.new("RGB", (10, 10)), MotorFalso(PLANILLA))
    ana, _ = Interprete("foto.jpg").interpretar(filas)
    assert ana.cedula == "1900000501"
    assert ana.motivos == ["leído de una imagen: confirma el número con el original"]


def test_imagen_sin_texto():
    assert leer_imagen(Image.new("RGB", (10, 10)), MotorFalso([])) == []
