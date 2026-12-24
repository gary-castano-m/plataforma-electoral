"""Prueba el armado de renglones con un OCR de mentira: rápido y siempre igual."""

import math

from PIL import Image

from extractor.ocr import Hoja, LectorDeTablas, LectorPorTextos, leer_imagen
from extractor.reglas import Interprete


class MotorFalso(LectorPorTextos):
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


def test_planilla_a_mano_con_nombres_en_dos_lineas_y_casillas_pegadas():
    """Todo inventado, pero con los tropiezos de una planilla de verdad."""
    textos = [
        (500, 10, 200, "FIRMES CON EJEMPLO"),  # membrete
        (100, 60, 80, "LÍDER:"), (700, 60, 100, "CEDULA:"), (1100, 60, 120, "TELÉFONO:"),
        (120, 95, 300, "Elsa Marin Prueba"), (720, 95, 200, "1900000900"),
        (100, 140, 30, "N°"), (300, 140, 250, "NOMBREY APELLIDOS"),
        (780, 140, 100, "CEDULA"), (980, 140, 120, "TELEFONO"), (1200, 140, 100, "PUESTO"),
        (105, 185, 15, "1"), (150, 185, 350, "Rosa Elena"), (450, 215, 200, "Vega Ficticia"),
        (700, 210, 200, "1900000501"), (940, 195, 200, "3000000001"),
        (105, 265, 15, "2"), (150, 265, 150, "Ana Ruiz"), (700, 270, 440, "19000005023000000002"),
        (105, 345, 15, "3"), (150, 345, 750, "Luis Mora Prueba/7900000503"),
        (105, 425, 15, "4"),
    ]  # fmt: skip
    filas = leer_imagen(Image.new("RGB", (10, 10)), MotorFalso(textos))
    registros = Interprete("foto.jpg", confiar_ocr=True).interpretar(filas)
    assert [(r.nombre, r.cedula) for r in registros] == [
        ("ROSA ELENA VEGA FICTICIA", "1900000501"),
        ("ANA RUIZ", "1900000502"),
        ("LUIS MORA PRUEBA", "1900000503"),
    ]
    assert {r.lider for r in registros} == {"ELSA MARIN PRUEBA"}
    assert [r.dudoso for r in registros] == [False, False, True]


class LectorDeTablasFalso(LectorDeTablas):
    def leer_tabla(self, imagen):
        personas = [("Ana Ruiz", "1.900.000.501"), ("Luz Díaz", "7900000502"), ("Iván Mora", "")]
        return Hoja(personas, lider="Elsa Marín Prueba")


def test_un_lector_que_devuelve_la_tabla_pasa_por_las_mismas_reglas():
    filas = leer_imagen(Image.new("RGB", (10, 10)), LectorDeTablasFalso(), "página 1")
    ana, luz, ivan = Interprete("foto.jpg", confiar_ocr=True).interpretar(filas)
    assert (ana.nombre, ana.cedula, ana.lider) == ("ANA RUIZ", "1900000501", "ELSA MARÍN PRUEBA")
    assert ana.dudoso  # no dice qué tan seguro está, así que ni con --confiar-ocr pasa directo
    assert ana.ubicacion == "página 1, persona 1"
    assert luz.cedula == "1900000502"
    assert ivan.cedula == ""
