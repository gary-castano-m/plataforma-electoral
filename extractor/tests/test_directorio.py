from datetime import date

import pytest

from extractor.alertas import revisar
from extractor.campanas import crear_campana
from extractor.directorio import nombre_y_codigo
from extractor.entregas import POR_LEER, cerrar, recibir

LUNES, UN_MES_DESPUES = date(2026, 12, 21), date(2027, 1, 21)
EDIL, OTRA = "Edil - Eva Gil", "Gobernación - Leo Paz"


def poner(raiz, carpeta, campana=EDIL, persona="Ana Ruiz;45000501"):
    crear_campana(raiz, campana, POR_LEER)
    archivo = raiz / POR_LEER / campana / carpeta / "lista.csv"
    archivo.parent.mkdir(parents=True, exist_ok=True)
    archivo.write_text(f"Nombre;Cédula\n{persona}\n", "utf-8")
    return archivo


@pytest.fixture
def raiz(tmp_path):
    poner(tmp_path, "Marta Gómez/Pedro Ruiz")
    for entrega in recibir(tmp_path, LUNES).entregas:
        cerrar(tmp_path, entrega)
    return tmp_path


@pytest.mark.parametrize(
    ("carpeta", "conocido"),
    [
        ("Marta Gomes", "Marta Gómez"),
        ("Martha Gómez", "Marta Gómez"),
        ("Marta Gómez Díaz", "Marta Gómez"),
        ("Gómez Marta", "Marta Gómez"),
        ("Marta Gómez/Pedro Ruis", "Marta Gómez / Pedro Ruiz"),
        ("Pedro Ruiz", "Marta Gómez / Pedro Ruiz"),  # llega como líder y ya era sublíder
        ("Julio Castro/Pedro Ruiz", "Marta Gómez / Pedro Ruiz"),
    ],
)
def test_si_se_parece_a_alguien_se_pregunta_y_no_se_archiva(raiz, carpeta, conocido):
    archivo = poner(raiz, carpeta, persona="Luz Díaz;45000502")
    recibido = recibir(raiz, UN_MES_DESPUES)
    nombre = carpeta.split("/")[-1]
    esperado = f'{EDIL}/{carpeta}: "{nombre}" se parece a "{EDIL} / {conocido}"'
    assert recibido.por_confirmar == [esperado]
    assert recibido.entregas == [] and archivo.exists()

    # Gary confirma que es otra persona: se archiva, y no se vuelve a preguntar.
    assert len(recibir(raiz, UN_MES_DESPUES, [nombre]).entregas) == 1
    poner(raiz, carpeta, persona="Hugo Cano;45000503")
    assert recibir(raiz, UN_MES_DESPUES).por_confirmar == []


@pytest.mark.parametrize("carpeta", ["marta gomez", "MARTA GÓMEZ/pedro ruiz", "Julio Castro"])
def test_el_mismo_o_uno_muy_distinto_entra_sin_preguntar(raiz, carpeta):
    poner(raiz, carpeta, persona="Luz Díaz;45000502")
    recibido = recibir(raiz, UN_MES_DESPUES)
    assert len(recibido.entregas) == 1 and not recibido.por_confirmar


def test_en_otra_campana_solo_se_pregunta_si_esta_escrito_distinto(raiz):
    poner(raiz, "Marta Gómez", OTRA)
    assert not recibir(raiz, UN_MES_DESPUES).por_confirmar
    poner(raiz, "Pedro Ruis", OTRA)
    assert recibir(raiz, UN_MES_DESPUES).por_confirmar == [
        f'{OTRA}/Pedro Ruis: "Pedro Ruis" se parece a "{EDIL} / Marta Gómez / Pedro Ruiz"'
    ]


def test_dos_parecidos_que_llegan_juntos_tambien_se_preguntan(tmp_path):
    poner(tmp_path, "Marta Gomes")
    poner(tmp_path, "Marta Gómez", persona="Luz Díaz;45000502")
    recibido = recibir(tmp_path, LUNES)
    assert len(recibido.entregas) == 1 and len(recibido.por_confirmar) == 1


def test_el_sublider_que_solo_estaba_en_la_hoja_ya_es_conocido(raiz):
    cedulas = raiz / EDIL / "Marta Gómez" / "Pedro Ruiz" / "2026-12-21" / "cedulas.csv"
    texto = cedulas.read_text("utf-8-sig")
    assert "PEDRO RUIZ" in texto
    cedulas.write_text(texto.replace("PEDRO RUIZ", "SARA LEÓN"), "utf-8-sig")
    poner(raiz, "Sara León")
    assert "PEDRO RUIZ" not in recibir(raiz, UN_MES_DESPUES).por_confirmar[0]
    assert len(recibir(raiz, UN_MES_DESPUES).por_confirmar) == 1
    # Debajo de Pedro es justo donde estaba: no hay nada que preguntar.
    poner(raiz, "Marta Gómez/Pedro Ruiz/Sara León", persona="Hugo Cano;45000503")
    assert len(recibir(raiz, UN_MES_DESPUES).entregas) == 1


@pytest.mark.parametrize(
    ("carpeta", "partes"),
    [
        ("Marta Gómez L-0042", ("Marta Gómez", "L-0042")),
        ("Marta Gómez (l-12345)", ("Marta Gómez", "L-12345")),
        ("Marta Gómez", ("Marta Gómez", "")),
        ("Marta L-42", ("Marta L-42", "")),
    ],
)
def test_nombre_y_codigo(carpeta, partes):
    assert nombre_y_codigo(carpeta) == partes


def test_con_codigo_se_distinguen_dos_que_se_llaman_igual(tmp_path):
    poner(tmp_path, "Marta Gómez L-0042")
    poner(tmp_path, "Marta Gómez L-0107", persona="Luz Díaz;45000502")
    recibido = recibir(tmp_path, LUNES)
    assert len(recibido.entregas) == 2 and not recibido.por_confirmar
    registro = cerrar(tmp_path, recibido.entregas[0])[0]
    assert (registro.lider, registro.sublider) == ("MARTA GÓMEZ", "")  # el código no es del nombre
    # Sin código no se sabe cuál de las dos es, y un código no cambia de nombre sin preguntar.
    poner(tmp_path, "Marta Gómez")
    assert len(recibir(tmp_path, LUNES).por_confirmar) == 2
    poner(tmp_path, "Rosa Vega L-0042")
    assert any("Rosa Vega" in d for d in recibir(tmp_path, LUNES).por_confirmar)


@pytest.mark.parametrize(
    ("una", "otra", "alerta"),
    [
        ("Marta Gómez L-0042", "Marta Gómez L-0107", False),
        ("Marta Gómez L-0042", "Marta Gómez", True),
        ("Marta Gómez L-0042", "Marta Gómez L-0042", True),
        ("Marta Gómez L-0042", "Tita Gómez L-0042", True),
    ],
)
def test_la_alerta_usa_el_codigo_si_lo_hay(tmp_path, una, otra, alerta):
    poner(tmp_path, una)
    poner(tmp_path, otra, "Edil - Leo Paz", "Luz Díaz;45000502")
    recibir(tmp_path, LUNES, ["Tita Gómez L-0042"])
    assert ("1 líder o sublíder" in revisar(tmp_path)) == alerta
