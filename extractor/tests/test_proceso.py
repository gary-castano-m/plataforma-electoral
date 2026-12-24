"""De punta a punta, con los archivos ficticios de samples/ y el OCR de verdad."""

import csv
import io
from pathlib import Path

import pytest
from docx import Document
from PIL import Image

from extractor.modelos import Registro
from extractor.ocr import OcrLocal
from extractor.proceso import guardar, listar_archivos, procesar_archivo

LISTADOS = Path(__file__).parent.parent / "samples" / "listados"


@pytest.fixture(scope="module")
def por_archivo():
    motor = OcrLocal()
    return {r.name: procesar_archivo(r, LISTADOS, motor) for r in listar_archivos(LISTADOS)}


@pytest.mark.parametrize(
    ("archivo", "cedulas", "lider"),
    [
        ("listado-word.docx", {"1900000101", "9000102"}, "MARTA GÓMEZ PRUEBA"),
        ("listado-parrafos.docx", {"1900000201", "80000202"}, "JULIO CASTRO PRUEBA"),
        ("listado-pdf.pdf", {f"190000030{i}" for i in range(1, 5)}, "NUBIA ORTIZ PRUEBA"),
        ("listado-excel.xlsx", {"1900000401", "1900000101"}, "RAÚL PAZ PRUEBA"),
    ],
)
def test_archivos_digitales(por_archivo, archivo, cedulas, lider):
    listos = [r for r in por_archivo[archivo] if not r.dudoso]
    assert {r.cedula for r in listos} == cedulas
    assert {r.lider for r in listos} == {lider}


@pytest.mark.parametrize("archivo", ["foto-planilla.jpg", "listado-escaneado.pdf"])
def test_imagenes(por_archivo, archivo):
    registros = por_archivo[archivo]
    assert [r.cedula for r in registros] == [
        "1900000501",
        "1900000502",
        "45000503",
        "1900000504",
        "190000050",
    ]
    assert all(r.dudoso for r in registros)


def test_formato_no_soportado_queda_reportado(por_archivo):
    [r] = por_archivo["listado-viejo.doc"]
    assert ".doc no soportado" in r.motivos[0]


def test_archivo_danado_no_tumba_el_proceso(tmp_path):
    (tmp_path / "roto.pdf").write_bytes(b"esto no es un pdf")
    [r] = procesar_archivo(tmp_path / "roto.pdf", tmp_path, OcrLocal())
    assert "no se pudo leer" in r.motivos[0]


def test_foto_pegada_en_word(tmp_path):
    doc = Document()
    contenido = io.BytesIO()
    Image.open(LISTADOS / "foto-planilla.jpg").save(contenido, "PNG")
    doc.add_picture(contenido)
    doc.save(tmp_path / "foto.docx")
    registros = procesar_archivo(tmp_path / "foto.docx", tmp_path, OcrLocal())
    assert registros[0].cedula == "1900000501"


def test_csv_separado_y_sin_formulas(tmp_path):
    destino = guardar(
        [
            Registro(cedula="45000503", nombre="ANA RUIZ", puesto="=1+1"),
            Registro(motivos=["falta la cédula"]),
        ],
        tmp_path,
    )

    def leer(nombre):
        with (destino / nombre).open(encoding="utf-8-sig", newline="") as f:
            return list(csv.DictReader(f, delimiter=";"))

    [listo] = leer("cedulas.csv")
    assert (listo["cedula"], listo["puesto"]) == ("45000503", "'=1+1")
    [dudoso] = leer("revision.csv")
    assert dudoso["motivo"] == "falta la cédula"
