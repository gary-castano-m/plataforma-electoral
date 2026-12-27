from datetime import date

import pytest

from extractor.campanas import crear_campana
from extractor.entregas import POR_LEER, cerrar, recibir
from extractor.modelos import Registro
from extractor.repetidas import DE_OTRO_SUBLIDER, HOJA, REGISTRO, Previo, marcar_repetidas

LETRAS = "ABCDEFGHIJKLMNÑO"


EDIL = "Edil - Ana Ruiz"


def hoja(numero, archivo="lunes.pdf", personas=15):
    """Una hoja inventada: cada persona tiene un nombre y una cédula que no se parecen a otros."""
    return [
        Registro(
            cedula=str(1900000000 + numero * 7919 * 100 + i * 37),
            nombre=f"{LETRAS[i] * 5} {LETRAS[numero % 16] * 6} {LETRAS[(i * 3) % 16] * 5}",
            archivo=archivo,
            ubicacion=f"página {numero}, renglón {i + 1}",
        )
        for i in range(personas)
    ]


def previos(*registros):
    return [Previo(r, "2026-12-21") for r in registros]


def nuevas(registros):
    return [r for r in registros if not r.repetido and not r.dudoso]


def test_dos_hojas_repetidas_entre_cinco():
    lunes = [r for n in range(1, 11) for r in hoja(n)]
    martes = [r for n in (11, 3, 12, 7, 13) for r in hoja(n, "martes.pdf")]
    marcar_repetidas(martes, previos(*lunes), "2026-12-22")
    assert len(nuevas(martes)) == 45
    repetidas = [r for r in martes if r.repetido]
    assert {r.repetido for r in repetidas} == {HOJA} and len(repetidas) == 30
    assert repetidas[0].ya_estaba == "2026-12-21, lunes.pdf, página 3, renglón 1"


@pytest.mark.parametrize("renglon", ["renglón", "fila", "línea", "párrafo", "persona"])
def test_reconoce_la_hoja_en_cualquier_formato(renglon):
    antes, ahora = hoja(1, "lunes"), hoja(1, "martes")
    for i in range(15):
        antes[i].ubicacion = ahora[i].ubicacion = f"{renglon} {i + 2}"
    marcar_repetidas(ahora, previos(*antes), "2026-12-22")
    assert {r.repetido for r in ahora} == {HOJA}


def test_la_misma_hoja_dos_veces_en_una_entrega():
    registros = hoja(1) + hoja(1, "otra-foto.jpg")
    marcar_repetidas(registros, [], "2026-12-22")
    assert [bool(r.repetido) for r in registros] == [False] * 15 + [True] * 15


def test_un_registro_suelto_no_vuelve_repetida_la_hoja():
    registros = hoja(2)
    registros[4] = hoja(1, "martes.pdf")[4]
    registros[4].ubicacion = "página 2, renglón 5"
    marcar_repetidas(registros, previos(*hoja(1)), "2026-12-22")
    assert [r.repetido for r in registros if r.repetido] == [REGISTRO]


def test_lo_que_agregaron_a_una_hoja_repetida_si_cuenta():
    registros = hoja(1, "martes.pdf", personas=15)
    marcar_repetidas(registros, previos(*hoja(1, personas=13)), "2026-12-22")
    assert nuevas(registros) == registros[13:]


def test_una_duda_ya_leida_no_se_revisa_otra_vez():
    antes, ahora = hoja(1), hoja(1, "martes.pdf")
    ahora[0].motivos, ahora[0].cedula = ["un dígito no se distingue"], "19007919?0"
    # Este quedó dudoso las dos veces: se revisa una sola.
    antes[1].motivos, ahora[1].motivos = ["dudoso"], ["dudoso"]
    marcar_repetidas(ahora, previos(*antes), "2026-12-22")
    assert (ahora[0].repetido, ahora[0].cedula) == (HOJA, antes[0].cedula)
    assert (ahora[1].repetido, ahora[1].cedula) == (HOJA, "")


def test_una_duda_vieja_que_ahora_se_lee_bien_cuenta():
    antes, ahora = hoja(1), hoja(1, "martes.pdf")
    antes[0].motivos, antes[0].cedula = ["un dígito no se distingue"], "19007919?0"
    marcar_repetidas(ahora, previos(*antes), "2026-12-22")
    assert nuevas(ahora) == [ahora[0]]


def test_la_misma_hoja_con_otro_numero_va_a_revision():
    ahora = hoja(1, "martes.pdf")
    ahora[0].cedula = "1055555555"
    marcar_repetidas(ahora, previos(*hoja(1)), "2026-12-22")
    assert "se leyó otro número" in ahora[0].motivos[0] and not ahora[0].repetido


def test_la_misma_cedula_con_otro_nombre_va_a_revision():
    ahora = Registro(cedula=hoja(1)[0].cedula, nombre="ZOILA QUINTERO", ubicacion="renglón 1")
    marcar_repetidas([ahora], previos(*hoja(1)), "2026-12-22")
    assert "otro nombre" in ahora.motivos[0] and not ahora.repetido


def test_se_distingue_lo_que_ya_entrego_otro_sublider():
    antes, ahora = hoja(1)[0], hoja(1, "martes.pdf")[0]
    antes.sublider, ahora.sublider = "SARA LEÓN", "PEDRO RUIZ"
    marcar_repetidas([ahora], previos(antes), "2026-12-22")
    assert ahora.repetido == DE_OTRO_SUBLIDER


def test_los_totales_de_dos_entregas_no_suman_dos_veces(tmp_path):
    def poner(nombre, registros):
        crear_campana(tmp_path, EDIL, POR_LEER)
        ruta = tmp_path / POR_LEER / EDIL / "Juan Mora" / nombre
        ruta.parent.mkdir(parents=True, exist_ok=True)
        filas = "".join(f"{r.nombre};{r.cedula}\n" for r in registros)
        ruta.write_text(f"Nombre;Cédula\n{filas}", "utf-8")

    def total(ruta):
        return len(ruta.read_text("utf-8-sig").splitlines()) - 1

    poner("lunes.csv", hoja(1) + hoja(2))
    lunes = recibir(tmp_path, date(2026, 12, 21)).entregas[0]
    cerrar(tmp_path, lunes)
    poner("martes.csv", hoja(2))  # la misma hoja, pero en otro archivo
    poner("martes2.csv", hoja(3))
    martes = recibir(tmp_path, date(2026, 12, 22)).entregas[0]
    cerrar(tmp_path, martes)
    assert (total(lunes / "cedulas.csv"), total(martes / "cedulas.csv")) == (30, 15)
    assert total(martes / "repetidas.csv") == 15
    assert total(tmp_path / EDIL / "Juan Mora" / "acumulado.csv") == 45


def test_una_mal_escrita_repetida_se_dice_una_sola_vez():
    antes, ahora = hoja(1), hoja(1, "martes.pdf")
    antes[0].cedula = ahora[0].cedula = "190000501"
    antes[0].mal_escrita = ahora[0].mal_escrita = "cédula de 9 dígitos: puede faltar uno"
    marcar_repetidas(ahora, previos(*antes), "2026-12-22")
    assert all(r.repetido for r in ahora)
