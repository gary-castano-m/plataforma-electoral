import csv
from datetime import date

import pytest
from PIL import Image

from extractor import entregas
from extractor.campanas import crear_campana
from extractor.entregas import POR_LEER, acumular, cerrar, entregas_de, pendientes, recibir
from extractor.lote import COLUMNAS_LECTURA

DIA_1, DIA_2 = date(2026, 12, 24), date(2027, 1, 25)


EDIL, GOBERNACION = "Edil - Ana Ruiz", "Gobernación - Leo Paz"


def poner(raiz, ruta, *personas, campana=EDIL):
    crear_campana(raiz, campana, POR_LEER)
    archivo = raiz / POR_LEER / campana / ruta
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
        "Edil - Ana Ruiz/Marta Gómez/2026-12-24",
        "Edil - Ana Ruiz/Marta Gómez/Pedro Ruiz/2026-12-24",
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

    filas = leer(tmp_path / EDIL / "Marta Gómez" / "acumulado.csv")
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
    assert recibido.repetidos == ["Edil - Ana Ruiz / Marta Gómez: copia.csv"]
    assert [e.parent.name for e in recibido.entregas] == ["Julio Castro"]
    # No se lee, pero tampoco se pierde.
    assert (tmp_path / EDIL / "Marta Gómez" / "2026-12-24 (2)" / "repetidos" / "copia.csv").exists()
    assert [f["estado"] for f in leer(tmp_path / EDIL / "entregas.csv")] == [
        "nuevo",
        "nuevo",
        "repetido",
    ]


def test_lo_que_no_dice_de_quien_es_se_queda(tmp_path):
    poner(tmp_path, "suelto.csv", ANA)
    poner(tmp_path, "Marta Gómez/foto.jpg.crdownload", ANA)
    recibido = recibir(tmp_path, DIA_1)
    assert recibido.sin_lider == ["Edil - Ana Ruiz/suelto.csv"]
    assert recibido.entregas == []
    assert (tmp_path / POR_LEER / EDIL / "suelto.csv").exists()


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
    assert sublider_de_la_hoja(tmp_path, "Marta Gómez", en_la_hoja) == ("MARTA GÓMEZ", sublider)


@pytest.mark.parametrize(
    ("en_la_hoja", "sublider"),
    [
        ("Sara León", "SARA LEÓN"),  # trabaja con Iván, no se pierde
        ("Iván Toro", "IVÁN TORO"),
        ("Marta Gómez", "IVÁN TORO"),  # la hoja nombra a quien dirige: sigue siendo de Iván
        ("", "IVÁN TORO"),
    ],
)
def test_sublideres_dentro_de_sublideres(tmp_path, en_la_hoja, sublider):
    carpeta = "Marta Gómez/Pedro Ruiz/Hugo Cano/Iván Toro"
    assert sublider_de_la_hoja(tmp_path, carpeta, en_la_hoja) == ("MARTA GÓMEZ", sublider)
    informe = tmp_path / EDIL / carpeta / "2026-12-24" / "informe.html"
    assert "Marta Gómez / Pedro Ruiz / Hugo Cano / Iván Toro" in informe.read_text("utf-8")


def sublider_de_la_hoja(tmp_path, carpeta, en_la_hoja):
    foto = tmp_path / POR_LEER / EDIL / carpeta / "hoja.jpg"
    crear_campana(tmp_path, EDIL, POR_LEER)
    foto.parent.mkdir(parents=True)
    Image.new("RGB", (900, 1200), "white").save(foto)
    entrega = recibir(tmp_path, DIA_1).entregas[0]
    for lectura in ("lectura1", "lectura2"):
        with (entrega / "trabajo" / f"{lectura}.csv").open("w", encoding="utf-8", newline="") as f:
            filas = [[1, 0, en_la_hoja, "", "", ""], [1, 1, *ANA, "", ""]]
            csv.writer(f, delimiter=";").writerows([COLUMNAS_LECTURA, *filas])
    registro = cerrar(tmp_path, entrega)[0]
    return registro.lider, registro.sublider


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


def test_el_mismo_lider_en_dos_campanas_no_se_mezcla(tmp_path):
    poner(tmp_path, "Marta Gómez/lista.csv", ANA, LUZ)
    poner(tmp_path, "Marta Gómez/lista.csv", ANA, LUZ, HUGO, campana=GOBERNACION)
    for entrega in recibir(tmp_path, DIA_1).entregas:
        cerrar(tmp_path, entrega)
        assert not (entrega / "repetidas.csv").exists()
    assert len(leer(tmp_path / EDIL / "Marta Gómez" / "acumulado.csv")) == 2
    assert len(leer(tmp_path / GOBERNACION / "Marta Gómez" / "acumulado.csv")) == 3
    informe = tmp_path / GOBERNACION / "Marta Gómez" / "2026-12-24" / "informe.html"
    assert "Campaña: Gobernación - Leo Paz" in informe.read_text("utf-8")


def test_el_mismo_archivo_en_dos_campanas_se_lee_y_se_avisa(tmp_path):
    poner(tmp_path, "Marta Gómez/lista.csv", ANA)
    recibir(tmp_path, DIA_1)
    poner(tmp_path, "Marta Gómez/lista.csv", ANA, campana=GOBERNACION)
    recibido = recibir(tmp_path, DIA_2)
    assert len(recibido.entregas) == 1 and not recibido.repetidos
    assert recibido.en_otra_campana == [
        "Gobernación - Leo Paz / Marta Gómez: lista.csv también está en Edil - Ana Ruiz"
    ]


@pytest.mark.parametrize(
    "ruta",
    [
        "suelto.csv",
        "Marta Gómez/lista.csv",
        "Marta Gómez/Pedro Ruiz/lista.csv",  # como se organizaba antes
        "Edil - Ana Ruis/Marta Gómez/lista.csv",  # nombre mal escrito: no es otra campaña
        "Concejo - Eva Gil/Marta Gómez/lista.csv",  # no se ha creado
    ],
)
def test_sin_una_campana_creada_no_se_adivina(tmp_path, ruta):
    crear_campana(tmp_path, EDIL, POR_LEER)
    (tmp_path / "Marta Gómez").mkdir()  # una entrega de antes no se vuelve campaña
    archivo = tmp_path / POR_LEER / ruta
    archivo.parent.mkdir(parents=True, exist_ok=True)
    archivo.write_text("Nombre;Cédula\nAna Ruiz;1900000501\n", "utf-8")
    recibido = recibir(tmp_path, DIA_1)
    assert (recibido.entregas, recibido.sin_campana) == ([], [ruta])
    assert archivo.exists()


def test_una_entrega_de_antes_pide_su_campana(tmp_path):
    with pytest.raises(ValueError, match="para quién es"):
        cerrar(tmp_path, tmp_path / "Marta Gómez" / "Pedro Ruiz" / "2026-12-24")
