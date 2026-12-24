import pytest

from extractor.modelos import Celda, Fila
from extractor.reglas import Interprete, buscar_numeros, leer_cedula, limpiar_nombre, revisar_cedula


def filas(*renglones):
    return [Fila([Celda(t) for t in r], f"fila {n}") for n, r in enumerate(renglones, 1)]


def leer(*renglones, **kwargs):
    return Interprete("prueba", **kwargs).interpretar(filas(*renglones))


@pytest.mark.parametrize("cedula", ["900102", "9000102", "45000503", "1900000101"])
def test_cedulas_con_forma_valida(cedula):
    assert revisar_cedula(cedula) is None


@pytest.mark.parametrize(
    "cedula", ["", "12345", "190000050", "3000000003", "2900000101", "19000001010", "0900102"]
)
def test_cedulas_dudosas(cedula):
    assert revisar_cedula(cedula)


@pytest.mark.parametrize(
    ("texto", "esperado"),
    [
        ("C.C. 1.900.000.101", ["1900000101"]),
        ("1 900 000 101", ["1900000101"]),
        ("12 1900000101", ["1900000101"]),  # el 12 es el número del renglón
        ("cel 300 000 0021", []),
        ("+57 3000000021 y 45.000.503", ["45000503"]),
        ("reunión del 12/05/2027", []),
    ],
)
def test_buscar_numeros(texto, esperado):
    assert buscar_numeros(texto) == esperado


def test_columna_de_cedula_acepta_puntos_mal_puestos():
    assert leer_cedula("1.900.00.0101", es_columna=True) == ("1900000101", None)


def test_letras_entre_numeros_se_corrigen_pero_van_a_revision():
    cedula, duda = leer_cedula("19OO0001l1", es_columna=True)
    assert cedula == "1900000111"
    assert duda


@pytest.mark.parametrize("es_columna", [True, False])
@pytest.mark.parametrize(
    ("texto", "propuesta"),
    [
        ("19OO900101", "1900900101"),
        ("19OO000101", "1900000101"),
        ("CC19OO900101", "1900900101"),
        ("1.9OO.900.101", "1900900101"),
        ("1.900.900.1O1", "1900900101"),
        ("1 900 900 1O1", "1900900101"),
        ("1 9O0 900 101", "1900900101"),
    ],
)
def test_un_pedazo_de_numero_no_se_toma_como_cedula(texto, propuesta, es_columna):
    """900101 tiene forma de cédula, pero aquí es un pedazo de otra: sería de otra persona."""
    cedula, duda = leer_cedula(texto, es_columna)
    assert cedula == propuesta
    assert "letras entre los números" in duda


@pytest.mark.parametrize("texto", ["1.900.900.1", "1.900.900.10", "19.00.900.101"])
def test_numero_con_puntos_cortado_no_pasa_como_listo(texto):
    _, duda = leer_cedula(texto, es_columna=False)
    assert duda


@pytest.mark.parametrize("es_columna", [True, False])
@pytest.mark.parametrize("texto", ["19A1900101", "19?900101", "19AA900101", "1900101G01"])
def test_un_simbolo_cualquiera_en_medio_tambien_es_duda(texto, es_columna):
    assert leer_cedula(texto, es_columna)[1]


def test_en_la_columna_no_pueden_sobrar_digitos():
    assert leer_cedula("19 _ 900101", es_columna=True)[1]


def test_letras_entre_numeros_no_ensucian_el_nombre():
    [r] = leer(["Ana Ruiz 19OO900101"])
    assert (r.nombre, r.cedula, r.dudoso) == ("ANA RUIZ", "1900900101", True)


def test_cedula_pegada_a_su_etiqueta():
    assert leer_cedula("CC1900000101", es_columna=False) == ("1900000101", None)


def test_limpiar_nombre():
    assert limpiar_nombre("1. Nombre: José  Núñez-Díaz C.C.") == "JOSÉ NÚÑEZ-DÍAZ"


def test_tabla_une_nombres_y_apellidos_y_hereda_el_lider():
    [r] = leer(
        ["Líder: Marta Gómez Prueba", "Barrio: Ejemplo"],
        ["No.", "Apellidos", "Nombres", "N° de cédula", "Celular", "Puesto de votación"],
        ["1", "Ruiz", "Ana", "1.900.000.101", "3000000001", "IE Ejemplo"],
        ["2", "", "", "", "", ""],
        ["Total: 1", "", "", "", "", ""],
    )
    assert (r.cedula, r.nombre, r.lider, r.puesto) == (
        "1900000101",
        "ANA RUIZ",
        "MARTA GÓMEZ PRUEBA",
        "IE Ejemplo",
    )
    assert not r.dudoso


def test_columna_lider_le_gana_al_encabezado():
    [r] = leer(
        ["Líder: Uno Prueba"],
        ["Cédula", "Nombre", "Nombre del líder"],
        ["45000503", "Ana Ruiz", "Dos Prueba"],
    )
    assert r.lider == "DOS PRUEBA"


def test_cambia_de_lider_y_sublider():
    a, b = leer(
        ["Líder: Uno Prueba"],
        ["Sublíder: Tres Prueba"],
        ["Ana Ruiz 45000503"],
        ["Líder: Dos Prueba"],
        ["Luz Díaz 45000504"],
    )
    assert (a.lider, a.sublider) == ("UNO PRUEBA", "TRES PRUEBA")
    assert (b.lider, b.sublider) == ("DOS PRUEBA", "")


def test_la_carpeta_da_el_lider():
    [r] = leer(["Ana Ruiz 45000503"], lider_carpeta="JULIO CASTRO")
    assert r.lider == "JULIO CASTRO"


def test_celular_sin_cedula_no_se_cuela_como_cedula():
    [r] = leer(["Cédula", "Nombre", "Celular"], ["", "Luz Díaz", "3000000004"])
    assert r.cedula == ""
    assert "celular" in r.motivos[0]


@pytest.mark.parametrize("texto", ["Ana Ruiz 45000503 45000504", "45000503", "Ana 45000503"])
def test_texto_libre_dudoso_va_a_revision(texto):
    [r] = leer([texto])
    assert r.dudoso


def test_los_parrafos_no_son_apoyos():
    assert leer(["Reunión del 12/05/2027 en el barrio"], ["Elecciones 2027"], [""]) == []


def test_ocr_inseguro_va_a_revision():
    fila = Fila([Celda("Ana Ruiz", 0.99), Celda("45000503", 0.97)], "renglón 1")
    [r] = Interprete("foto.jpg").interpretar([fila])
    assert r.cedula == "45000503"
    assert r.dudoso


def test_uno_inicial_que_parece_siete_se_propone_pero_va_a_revision():
    cedula, duda = leer_cedula("7900000101", es_columna=True)
    assert cedula == "1900000101"
    assert "debe ser un 1" in duda
    # Con 8 dígitos sí puede empezar por 7: no se toca.
    assert leer_cedula("73000101", es_columna=True) == ("73000101", None)
