import csv
from datetime import date

import pytest
from PIL import Image

from extractor import entregas
from extractor.entregas import POR_LEER, acumular, cerrar, entregas_de, pendientes, recibir
from extractor.lote import COLUMNAS_LECTURA

DIA_1, DIA_2 = date(2026, 12, 24), date(2027, 1, 25)


def poner(raiz, ruta, *personas):
    archivo = raiz / POR_LEER / ruta
    archivo.parent.mkdir(parents=True, exist_ok=True)
    filas = "".join(f"{nombre};{cedula}\n" for nombre, cedula in personas)
    archivo.write_text(f"Nombre;Cédula\n{filas}", "utf-8")


def leer(ruta):
    with ruta.open(encoding="utf-8-sig", newline="") as f:
        return list(csv.DictReader(f, delimiter=";"))


ANA, LUZ, HUGO = ("Ana Ruiz", "1900000501"), ("Luz Díaz", "45000502"), ("Hugo Cano", "45000503")


def test_cada_entrega_queda_por_persona_y_fecha(tmp_path):
    poner(tmp_path, "Marta Gómez/lista.csv", ANA)
    poner(tmp_path, "Marta Gómez/Pedro Ruiz/lista.csv", LUZ)
    recibido = recibir(tmp_path, DIA_1)
    assert [e.relative_to(tmp_path).as_posix() for e in recibido.entregas] == [
        "Marta Gómez/2026-12-24",
        "Marta Gómez/Pedro Ruiz/2026-12-24",
    ]
    assert not [r for r in (tmp_path / POR_LEER).rglob("*") if r.is_file()]
    assert (recibido.entregas[0] / "originales" / "lista.csv").exists()
    assert list(pendientes(tmp_path)) == recibido.entregas

    for entrega in recibido.entregas:
        cerrar(tmp_path, entrega)
    assert list(pendientes(tmp_path)) == []
    fila = leer(recibido.entregas[1] / "cedulas.csv")[0]
    assert (fila["lider"], fila["sublider"]) == ("MARTA GÓMEZ", "PEDRO RUIZ")


def test_el_acumulado_guarda_la_primera_fecha(tmp_path):
    poner(tmp_path, "Marta Gómez/lista.csv", ANA, LUZ)
    cerrar(tmp_path, recibir(tmp_path, DIA_1).entregas[0])
    # Un mes después, escrito distinto: es la misma persona y repite una cédula.
    poner(tmp_path, "marta gomez/otra.csv", LUZ, HUGO)
    segunda = recibir(tmp_path, DIA_2).entregas[0]
    assert segunda.parent.name == "Marta Gómez"
    cerrar(tmp_path, segunda)

    filas = leer(tmp_path / "Marta Gómez" / "acumulado.csv")
    assert [(f["cedula"], f["primera_entrega"], f["veces"]) for f in filas] == [
        ("1900000501", "2026-12-24", "1"),
        ("45000502", "2026-12-24", "2"),
        ("45000503", "2027-01-25", "1"),
    ]


def test_el_mismo_archivo_no_se_lee_dos_veces(tmp_path):
    poner(tmp_path, "Marta Gómez/lista.csv", ANA)
    recibir(tmp_path, DIA_1)
    poner(tmp_path, "Marta Gómez/copia.csv", ANA)
    poner(tmp_path, "Julio Castro/lista.csv", ANA)  # de otro líder sí se lee: cuenta para él
    recibido = recibir(tmp_path, DIA_1)
    assert recibido.repetidos == ["Marta Gómez: copia.csv"]
    assert [e.parent.name for e in recibido.entregas] == ["Julio Castro"]
    # No se lee, pero tampoco se pierde.
    assert (tmp_path / "Marta Gómez" / "2026-12-24 (2)" / "repetidos" / "copia.csv").exists()
    assert [f["estado"] for f in leer(tmp_path / "entregas.csv")] == ["nuevo", "nuevo", "repetido"]


def test_lo_que_no_dice_de_quien_es_se_queda(tmp_path):
    poner(tmp_path, "suelto.csv", ANA)
    poner(tmp_path, "Marta Gómez/foto.jpg.crdownload", ANA)
    recibido = recibir(tmp_path, DIA_1)
    assert recibido.sin_lider == ["suelto.csv"]
    assert recibido.entregas == []
    assert (tmp_path / POR_LEER / "suelto.csv").exists()


@pytest.mark.parametrize(
    ("en_la_hoja", "sublider"),
    [
        ("Sara León", "SARA LEÓN"),
        ("Sara Gómez", "SARA GÓMEZ"),
        ("Marta Gómez Díaz", ""),
        ("MARTA GOMES", ""),
        ("", ""),
    ],
)
def test_otro_nombre_escrito_en_la_hoja_queda_como_sublider(tmp_path, en_la_hoja, sublider):
    foto = tmp_path / POR_LEER / "Marta Gómez" / "hoja.jpg"
    foto.parent.mkdir(parents=True)
    Image.new("RGB", (900, 1200), "white").save(foto)
    entrega = recibir(tmp_path, DIA_1).entregas[0]
    for lectura in ("lectura1", "lectura2"):
        with (entrega / "trabajo" / f"{lectura}.csv").open("w", encoding="utf-8", newline="") as f:
            filas = [[1, 0, en_la_hoja, "", "", ""], [1, 1, *ANA, "", ""]]
            csv.writer(f, delimiter=";").writerows([COLUMNAS_LECTURA, *filas])
    registro = cerrar(tmp_path, entrega)[0]
    assert (registro.lider, registro.sublider) == ("MARTA GÓMEZ", sublider)


def test_una_entrega_cerrada_no_se_pisa(tmp_path):
    poner(tmp_path, "Marta Gómez/lista.csv", ANA)
    entrega = recibir(tmp_path, DIA_1).entregas[0]
    cerrar(tmp_path, entrega)
    with pytest.raises(FileExistsError):
        cerrar(tmp_path, entrega)


def test_las_entregas_van_en_orden_de_llegada(tmp_path):
    for nombre in ("2026-12-24 (10)", "2027-01-02", "2026-12-24", "2026-12-24 (2)", "Pedro"):
        (tmp_path / nombre).mkdir()
    orden = ["2026-12-24", "2026-12-24 (2)", "2026-12-24 (10)", "2027-01-02"]
    assert [r.name for r in entregas_de(tmp_path)] == orden
    assert acumular(tmp_path) == 0


@pytest.mark.parametrize("nombre", ["2026-12-24", "por leer"])
def test_nombres_que_dañarian_el_archivo(tmp_path, nombre):
    with pytest.raises(ValueError):
        entregas._carpeta_de(tmp_path, nombre)
