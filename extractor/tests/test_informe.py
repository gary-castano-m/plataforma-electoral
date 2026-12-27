import re
from datetime import date
from html import unescape

import pytest

from extractor.campanas import crear_campana
from extractor.entregas import POR_LEER, cerrar, recibir
from extractor.informe import _motivo_corto, fecha_larga

EDIL = "Edil - Ana Ruiz"


def entregar(raiz, dia, **archivos):
    crear_campana(raiz, EDIL, POR_LEER)
    carpeta = raiz / POR_LEER / EDIL / "Juan Mora"
    carpeta.mkdir(parents=True, exist_ok=True)
    for nombre, filas in archivos.items():
        (carpeta / f"{nombre}.csv").write_text("Nombre;Cédula\n" + "\n".join(filas), "utf-8")
    recibido = recibir(raiz, dia)
    for entrega in recibido.entregas:
        cerrar(raiz, entrega)
    ultima = max(r for r in (raiz / EDIL / "Juan Mora").iterdir() if r.is_dir())
    pagina = re.sub(r"<[^>]+>", " ", (ultima / "informe.html").read_text("utf-8"))
    return " ".join(unescape(pagina).split())


NOMBRES = ["Ana Ruiz", "Luz Díaz", "Hugo Cano", "Sara León", "Iván Toro"]


def hoja(numero):
    return [f"{n} {'ABCDEFGH'[numero] * 7};{45000000 + numero * 1000 + i}" for i, n in
            enumerate(NOMBRES)]  # fmt: skip


LUNES, MARTES = date(2026, 12, 21), date(2026, 12, 22)


def test_explica_por_que_bajo_el_total(tmp_path):
    entregar(tmp_path, LUNES, h1=hoja(1), h2=hoja(2), h3=hoja(3))
    repetida = [*hoja(3), ""]  # otro archivo, la misma hoja
    texto = entregar(
        tmp_path, MARTES, m1=hoja(4), m2=repetida, m3=[*hoja(5), hoja(1)[0], "Leo Paz;3001234567"]
    )
    assert "Presentó 17 registros y cuentan 10 ." in texto
    assert "1 hoja repetida −5" in texto
    assert "Registros sueltos repetidos −1" in texto
    assert "Cédula mal escrita −1" in texto
    assert "Mal escrita: así está en el listado, parece un celular" in texto
    assert (
        "m2.csv es la misma hoja que ya estaba en la entrega del 21 de diciembre de 2026 (h3.csv). "
        "No se cuentan sus 5 registros otra vez." in texto
    )
    assert "En 2 entregas ha presentado 32 registros y tiene 25 cédulas distintas" in texto
    assert texto.count("Cuenta: es la primera vez") == 10


def test_un_archivo_identico_tambien_se_explica(tmp_path):
    entregar(tmp_path, LUNES, h1=hoja(1))
    texto = entregar(tmp_path, MARTES, copia=hoja(1))
    assert "Presentó 5 registros y cuentan 0 ." in texto
    assert "En 2 entregas ha presentado 10 registros y tiene 5 cédulas distintas" in texto
    assert "copia.csv es una copia exacta de la entrega del 21 de diciembre de 2026." in texto


def test_un_archivo_que_no_se_pudo_leer_no_pasa_en_silencio(tmp_path):
    texto = entregar(tmp_path, LUNES, h1=hoja(1), vacio=[])
    assert "Presentó 5 registros y cuentan 5 ." in texto
    assert "vacio.csv: no se encontró ninguna cédula en el archivo" in texto


def test_un_nombre_con_codigo_no_daña_la_pagina(tmp_path):
    entregar(tmp_path, LUNES, h1=[*hoja(1), "Ana <script>alert(1)</script> Ruiz;45009999"])
    pagina = (tmp_path / EDIL / "Juan Mora" / "2026-12-21" / "informe.html").read_text("utf-8")
    assert "<script" not in pagina.lower()


@pytest.mark.parametrize(
    ("entrega", "texto"),
    [
        ("2026-12-01", "1 de diciembre de 2026"),
        ("2027-01-25 (2)", "25 de enero de 2027, entrega 2 del día"),
    ],
)
def test_fecha_larga(entrega, texto):
    assert fecha_larga(entrega) == texto


@pytest.mark.parametrize(
    ("motivo", "corto"),
    [
        ("no es seguro: el 1 parece 7; las lecturas no coinciden", "algo no se distingue bien"),
        ("la misma cédula está con otro nombre en a.pdf", "la misma cédula está con otro nombre"),
    ],
)
def test_motivo_corto(motivo, corto):
    assert _motivo_corto(motivo) == corto
