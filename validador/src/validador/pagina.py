"""Maneja el navegador: abre la página, escribe la cédula y se detiene en el captcha.

El captcha siempre lo resuelve una persona. Aquí no hay nada para resolverlo, saltarlo ni disimular
que el navegador lo abrió un programa. Si la página bloquea o cambia, se para y se avisa.
"""

import time
from collections.abc import Iterator
from contextlib import contextmanager

from playwright.sync_api import Error as ErrorDelNavegador
from playwright.sync_api import Locator, Page, sync_playwright

from .respuesta import Contenido, Respuesta, bloqueada, digitos, entender

CAPTCHA = "iframe[src*='recaptcha'], iframe[src*='hcaptcha'], iframe[src*='turnstile'], .captcha"
CASILLAS = "input:not([type]), input[type=text], input[type=number], input[type=tel]"
LEER = """() => {
    const visible = e => e.getClientRects().length > 0;
    const celdas = f => [...f.children].map(c => c.innerText.trim());
    const listas = [...document.querySelectorAll('dt')].filter(visible)
        .filter(t => t.nextElementSibling)
        .map(t => [t.innerText.trim(), t.nextElementSibling.innerText.trim()]);
    return {
        filas: [...document.querySelectorAll('tr')].filter(visible).map(celdas).concat(listas),
        lineas: document.body.innerText.split('\\n').map(l => l.trim()).filter(Boolean),
    };
}"""


class HayQueParar(Exception):
    """La página no está como se esperaba. No se insiste: una persona tiene que mirar."""


class VentanaCerrada(Exception):
    """La persona cerró el navegador: es su forma de terminar."""


class Pagina:
    def __init__(self, page: Page, direccion: str):
        self._page = page
        self._direccion = direccion
        self._cedula = ""
        self._antes = Contenido()

    def preparar(self, cedula: str) -> None:
        """Abre la página, escribe la cédula y deja el captcha a la vista."""
        try:
            llegada = self._page.goto(self._direccion, wait_until="domcontentloaded")
            if llegada and llegada.status >= 400:
                raise HayQueParar(f"la página respondió con el error {llegada.status}")
            self._casilla().fill(cedula)
            captcha = self._page.locator(CAPTCHA).first
            if captcha.count():
                captcha.scroll_into_view_if_needed()
            self._page.bring_to_front()
            self._cedula = cedula
            self._antes = self._leer()
        except ErrorDelNavegador as error:
            self._explicar(error)
        if bloqueada(self._antes):
            raise HayQueParar("la página está bloqueando las consultas")

    def esperar(self, segundos: float) -> Respuesta | None:
        """Espera a que la persona resuelva el captcha y consulte. None si se acabó el tiempo."""
        limite = time.monotonic() + segundos
        while time.monotonic() < limite:
            try:
                self._page.wait_for_timeout(300)
                ahora = self._leer()
            except ErrorDelNavegador as error:
                if self._page.is_closed() or not _cambiando_de_pagina(error):
                    self._explicar(error)
                continue
            if bloqueada(ahora):
                raise HayQueParar("la página está bloqueando las consultas")
            if respuesta := entender(self._antes, ahora):
                self._exigir_que_sea_de_la_misma(respuesta, ahora)
                return respuesta
        return None

    def _casilla(self) -> Locator:
        """El campo de la cédula: el único que se puede llenar. Si hay más de uno, no se adivina."""
        casillas = self._page.locator(CASILLAS).filter(visible=True)
        try:
            casillas.first.wait_for(timeout=15_000)
        except ErrorDelNavegador as error:
            if self._page.is_closed():
                raise
            if bloqueada(self._leer()):
                raise HayQueParar("la página está bloqueando las consultas") from error
            raise HayQueParar("no encuentro dónde escribir la cédula: la página cambió") from error
        if casillas.count() > 1:
            raise HayQueParar("hay varias casillas para escribir y no sé cuál es la de la cédula")
        return casillas.first

    def _exigir_que_sea_de_la_misma(self, respuesta: Respuesta, ahora: Contenido) -> None:
        """Si alguien escribió otro número en la página, esa respuesta no es de esta persona."""
        mostrada = respuesta.datos.get("cedula")
        if mostrada is None:
            escritas = self._page.locator(CASILLAS).evaluate_all("cs => cs.map(c => c.value)")
            a_la_vista = [digitos(t) for t in (*escritas, *ahora.lineas)]
            es_la_misma = any(self._cedula in numero for numero in a_la_vista)
        else:
            es_la_misma = digitos(mostrada) == self._cedula
        if not es_la_misma:
            raise HayQueParar("la respuesta no es de la cédula que se estaba consultando")

    def _leer(self) -> Contenido:
        visto = self._page.evaluate(LEER)
        return Contenido(tuple(map(tuple, visto["filas"])), tuple(visto["lineas"]))

    def _explicar(self, error: ErrorDelNavegador) -> None:
        if self._page.is_closed() or "has been closed" in str(error):
            raise VentanaCerrada from error
        raise HayQueParar(f"no se pudo usar la página ({error.message.splitlines()[0]})") from error


def _cambiando_de_pagina(error: ErrorDelNavegador) -> bool:
    return "context was destroyed" in str(error) or "navigat" in str(error)


@contextmanager
def navegador(a_la_vista: bool = True) -> Iterator[Page]:
    """El Chrome o el Edge que ya está instalado, en una ventana aparte que no guarda nada."""
    with sync_playwright() as playwright:
        abierto = None
        for cual in ("chrome", "msedge", None):
            try:
                abierto = playwright.chromium.launch(channel=cual, headless=not a_la_vista)
                break
            except ErrorDelNavegador as error:
                ultimo = error
        if abierto is None:
            raise HayQueParar("no encuentro Chrome ni Edge en este computador") from ultimo
        try:
            yield abierto.new_context(locale="es-CO").new_page()
        finally:
            abierto.close()
