"""Con un navegador de verdad y la página inventada. Ninguna prueba sale de este computador."""

import pytest

from validador.__main__ import validar
from validador.ensayo import pagina_de_ensayo
from validador.pagina import HayQueParar, Pagina, VentanaCerrada, navegador


@pytest.fixture(scope="module")
def ventana():
    with navegador(a_la_vista=False) as page:
        yield page


@pytest.fixture
def direccion():
    with pagina_de_ensayo() as url:
        yield url


def persona(page):
    """Lo que hace quien está frente a la pantalla."""
    page.locator("#humano").check()
    page.get_by_role("button", name="Consultar").click()


def test_prepara_la_consulta_y_se_detiene_en_el_captcha(ventana, direccion):
    pagina = Pagina(ventana, direccion)

    pagina.preparar("1900000101")

    assert ventana.locator("#numero").input_value() == "1900000101"
    assert not ventana.locator("#humano").is_checked()
    assert pagina.esperar(1) is None


def test_despues_del_captcha_toma_la_respuesta(ventana, direccion):
    pagina = Pagina(ventana, direccion)
    pagina.preparar("1900000101")
    persona(ventana)

    datos = pagina.esperar(5).datos

    assert datos["puesto"] == "COLEGIO INVENTADO DE LA LOMA"
    assert datos["municipio"] == "CARTAGENA"
    assert datos["mesa"] == "4"


def test_no_acepta_la_respuesta_de_otra_cedula(ventana, direccion):
    pagina = Pagina(ventana, direccion)
    pagina.preparar("1900000101")
    ventana.locator("#numero").fill("1900000102")
    persona(ventana)

    with pytest.raises(HayQueParar, match="no es de la cédula"):
        pagina.esperar(5)


@pytest.mark.parametrize(
    ("html", "codigo", "motivo"),
    [
        ("<h1>Access Denied</h1>", 403, "error 403"),
        ("<h1>Access Denied</h1><input>", 200, "bloqueando"),
        ("<input><input>", 200, "varias casillas"),
    ],
)
def test_si_la_pagina_bloquea_o_cambia_se_para(ventana, html, codigo, motivo):
    ventana.route(
        "http://pagina.prueba/",
        lambda r: r.fulfill(status=codigo, body=html, content_type="text/html"),
    )

    with pytest.raises(HayQueParar, match=motivo):
        Pagina(ventana, "http://pagina.prueba/").preparar("1900000101")
    ventana.unroute_all()


def test_cerrar_la_ventana_es_terminar(ventana, direccion):
    otra = ventana.context.new_page()
    pagina = Pagina(otra, direccion)
    pagina.preparar("1900000101")
    otra.close()

    with pytest.raises(VentanaCerrada):
        pagina.esperar(5)


class PlataformaDePrueba:
    def __init__(self, *cedulas):
        self.cedulas = cedulas
        self.anotadas = {}

    def pendientes(self, campana, cuantas):
        return [{"cedula": c, "nombres": ["Ana Prueba"], "puestos": []} for c in self.cedulas]

    def anotar(self, campana, cedula, respuesta, quien):
        self.anotadas[cedula] = respuesta.resultado
        return [
            {
                "situacion": respuesta.resultado,
                "entregadoPor": "Marta Prueba",
                "advertencia": "",
                "censo": {"faltaLocalidad": False},
            }
        ]


class PaginaConPersona(Pagina):
    def esperar(self, segundos):
        persona(self._page)
        return super().esperar(5)


@pytest.mark.parametrize(
    ("contesta", "anotadas"),
    [
        ("s", {"1900000101": "EN_CENSO", "1900000110": "FUERA_DEL_CENSO"}),
        ("n", {"1900000101": "EN_CENSO"}),
    ],
)
def test_que_no_este_en_el_censo_lo_confirma_la_persona(ventana, direccion, contesta, anotadas):
    plataforma = PlataformaDePrueba("1900000101", "1900000110")

    validar(plataforma, "x", PaginaConPersona(ventana, direccion), "Gary", 20, lambda _: contesta)

    assert plataforma.anotadas == anotadas
