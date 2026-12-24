from pathlib import Path

import pytest
from PIL import Image

from extractor.comparar import Puntaje, Respuesta, calificar, leer_respuestas, medir
from extractor.modelos import Registro
from extractor.ocr import Hoja, LectorDeTablas, OcrLocal
from extractor.respuestas import crear_pagina, leer_paginas

LISTADOS = Path(__file__).parent.parent / "samples" / "listados"


def test_separa_los_tipos_de_error():
    respuestas = [
        Respuesta(1, "1900000501", "Ana Ruiz"),
        Respuesta(1, "1900000502", "Luz Díaz"),
        Respuesta(1, "45000503", "Iván Mora"),
        Respuesta(1, "45000504", "Sara León"),
        Respuesta(1, "", "Hugo Cano"),  # no se distingue en la hoja: no cuenta como cédula
    ]
    registros = [
        Registro(cedula="1900000501", nombre="ANA RUIZ"),
        Registro(cedula="1900000602", nombre="LUZ DIAZ"),  # otra persona, y parece correcta
        Registro(cedula="450005", nombre=""),  # el 6 tiene forma válida
        Registro(cedula="", nombre="SARA LEON"),
        Registro(cedula="", nombre="FIRMA"),  # de más
    ]
    p = Puntaje()
    calificar(respuestas, registros, p)
    assert (p.cedulas, p.exactas, p.equivocadas_creibles, p.sin_leer) == (4, 1, 2, 1)
    assert (p.nombres, p.nombres_parecidos, p.sobrantes) == (5, 3, 1)


def test_el_orden_en_que_lee_no_cambia_el_puntaje():
    respuestas = [Respuesta(1, "1900000501"), Respuesta(1, "1900000502")]
    registros = [Registro(cedula="1900000502"), Registro(cedula="1900000501")]
    p = Puntaje()
    calificar(respuestas, registros, p)
    assert p.exactas == 2


def test_mide_cualquier_lector_por_pagina():
    class Falso(LectorDeTablas):
        def leer_tabla(self, imagen):
            return Hoja([("Ana Ruiz", "1900000501")])

    hoja = Image.new("RGB", (10, 10))
    respuestas = [Respuesta(1, "1900000501", "Ana Ruiz"), Respuesta(2, "1900000502", "Luz Díaz")]
    p = medir(Falso(), {1: hoja, 2: hoja}, respuestas)
    assert (p.cedulas, p.exactas) == (2, 1)


def test_el_lector_local_sobre_la_planilla_ficticia():
    cedulas = ["1900000501", "1900000502", "45000503", "1900000504", "190000050"]
    respuestas = [Respuesta(1, c) for c in cedulas]
    with Image.open(LISTADOS / "foto-planilla.jpg") as foto:
        p = medir(OcrLocal(), {1: foto}, respuestas)
    assert (p.exactas, p.sobrantes) == (5, 0)


def test_pagina_de_respuestas_sale_vacia_y_no_usa_internet():
    html = crear_pagina({4: Image.new("RGB", (10, 10))}, renglones=3, titulo="<Lista>")
    assert html.count('data-pagina="4"') == 6
    assert "value=" not in html
    assert "http" not in html
    assert "&lt;Lista&gt;" in html
    assert "{{" not in html


def test_leer_respuestas_del_csv(tmp_path):
    ruta = tmp_path / "respuestas.csv"
    ruta.write_text("\ufeffpagina;renglon;cedula;nombre\r\n4;1;45000503;José Núñez\r\n", "utf-8")
    assert leer_respuestas(ruta) == [Respuesta(4, "45000503", "José Núñez")]


@pytest.mark.parametrize(("texto", "paginas"), [("4,1,4", [1, 4]), ("7", [7])])
def test_leer_paginas(texto, paginas):
    assert leer_paginas(texto) == paginas
