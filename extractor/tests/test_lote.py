import csv
import json

import pytest
from PIL import Image

from extractor import lote
from extractor.lote import COLUMNAS_LECTURA, Leido, cruzar, decidir, por_desempatar, preparar


def escribir(trabajo, nombre, filas):
    with (trabajo / f"{nombre}.csv").open("w", encoding="utf-8", newline="") as f:
        csv.writer(f, delimiter=";").writerows([COLUMNAS_LECTURA, *filas])


@pytest.fixture
def trabajo(tmp_path):
    (tmp_path / "entrada").mkdir()
    Image.new("RGB", (900, 1200), "white").save(tmp_path / "entrada" / "hoja.jpg")
    preparar(tmp_path / "entrada", tmp_path / "lote")
    return tmp_path / "lote"


def test_preparar_separa_lo_digital_de_lo_que_hay_que_leer(tmp_path):
    entrada = tmp_path / "entrada"
    entrada.mkdir()
    Image.new("RGB", (900, 1200), "white").save(entrada / "hoja.jpg")
    (entrada / "lista.csv").write_text("Nombre;Cédula\nAna Ruiz;1900000501\n", "utf-8")
    (entrada / "viejo.doc").write_bytes(b"x")

    assert preparar(entrada, tmp_path / "lote") == (1, 2)
    datos = json.loads((tmp_path / "lote" / "lote.json").read_text("utf-8"))
    assert [h["archivo"] for h in datos["hojas"]] == ["hoja.jpg"]
    assert [bool(r["motivos"]) for r in datos["digitales"]] == [False, True]
    assert len(list((tmp_path / "lote" / "lectura1").iterdir())) == 2
    assert len(list((tmp_path / "lote" / "lectura2").iterdir())) == 3
    with pytest.raises(FileExistsError):
        preparar(entrada, tmp_path / "lote")


@pytest.mark.parametrize(
    ("cedulas", "lista"),
    [
        (["1900000501", "1900000501"], True),
        (["1900000501", "1900000507"], False),
        (["19000005?1", "19000005?1"], False),
        (["1900000501"], False),
        (["19000005?1", "1900000501", "1900000501"], True),
        (["1900000501", "1900000507", "1900000507"], True),
        (["19000005?1", "19000005?1", "1900000501"], False),  # la tercera no decide sola
        (["1900000501", "1900000501", "19000005?1"], False),  # la duda de la tercera pesa
        (["190000501", "190000501"], False),  # iguales, pero de 9 dígitos
        (["19l0000501", "19l0000501"], False),
        (["", ""], False),
    ],
)
def test_solo_sale_lista_con_dos_lecturas_seguras_iguales(cedulas, lista):
    _, motivos, mal_escrita = decidir([Leido("Ana Ruiz", c) for c in cedulas])
    assert (not motivos and not mal_escrita) == lista


def test_mal_escrita_no_es_lo_mismo_que_dudosa():
    nueve = Leido("Ana Ruiz", "190000501", nota="solo tiene 9 dígitos y se leen bien")
    assert decidir([nueve, nueve]) == (
        Leido("Ana Ruiz", "190000501"), [], "cédula de 9 dígitos: puede faltar uno"
    )  # fmt: skip
    # Si las lecturas no coinciden, el error puede ser nuestro: primero se mira la hoja.
    _, motivos, mal_escrita = decidir([nueve, Leido("Ana Ruiz", "1900000501"), nueve])
    assert "las lecturas no coinciden" in motivos and not mal_escrita
    _, motivos, mal_escrita = decidir([Leido("Ana Ruiz", "1900000501"), nueve])
    assert motivos and not mal_escrita


def test_la_nota_explica_y_la_duda_frena():
    clara = Leido("Ana Ruiz", "1900000501", nota="el 7 lleva raya y este no")
    assert decidir([clara, clara])[1] == []
    dudosa = Leido("Ana Ruiz", "1900000501", duda="el último está tachado")
    assert decidir([clara, dudosa])[1] == ["no es seguro: el último está tachado"]


def test_cruzar(trabajo):
    lider = [1, 0, "Iván Mora", "", "", ""]
    comunes = [
        lider,
        [1, 1, "Ana Ruiz", "1.900.000.501", "", ""],
        [1, 2, "Luz Díaz", "45000502", "", ""],
        [1, 3, "Hugo Cano", "45000502", "", ""],  # la misma cédula para otra persona
    ]
    escribir(trabajo, "lectura1", [*comunes, [1, 4, "Sara León", "45000504", "", ""]])
    escribir(trabajo, "lectura2", [*comunes, [1, 4, "Sara León", "45000509", "", ""]])
    assert por_desempatar(trabajo) == ["hoja 1: renglones 4"]

    registros = cruzar(trabajo)
    assert [r.dudoso for r in registros] == [False, True, True, True]
    assert registros[0].cedula == "1900000501"
    assert registros[0].lider == "IVÁN MORA"
    assert registros[0].ubicacion == "foto, renglón 1"
    assert "otro nombre" in registros[1].motivos[0]

    escribir(trabajo, "lectura3", [[1, 4, "Sara León", "45000504", "4 abierto arriba", ""]])
    assert not cruzar(trabajo)[3].dudoso


def test_cedula_con_dos_nombres_marca_los_dos_renglones(trabajo):
    # Estos dos nombres se parecen 0,53 o 0,74 según el orden: antes se marcaba solo uno.
    filas = [[1, 1, "Oscar Ruiz", "45000502", "", ""], [1, 2, "Sandro Ruiz", "45000502", "", ""]]
    for nombre in lote.FRANJAS:
        escribir(trabajo, nombre, filas)
    assert [r.dudoso for r in cruzar(trabajo)] == [True, True]


def test_una_hoja_sin_personas_no_se_pierde(trabajo):
    for nombre in lote.FRANJAS:
        escribir(trabajo, nombre, [])
    assert cruzar(trabajo)[0].motivos == ["ninguna lectura encontró personas en esta hoja"]


@pytest.mark.parametrize(
    "filas", [[[7, 1, "Ana Ruiz", "45000501", "", ""]], [[1, 1, "A", "1", "", ""]] * 2]
)
def test_una_lectura_mal_escrita_se_rechaza(trabajo, filas):
    for nombre in lote.FRANJAS:
        escribir(trabajo, nombre, filas)
    with pytest.raises(ValueError):
        cruzar(trabajo)
