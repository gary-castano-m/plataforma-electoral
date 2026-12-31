"""Lo que se le pide al backend."""

import contextlib
import json
import urllib.error
import urllib.parse
import urllib.request
from getpass import getpass
from http.cookiejar import CookieJar

from .respuesta import Respuesta, simple

API = "http://127.0.0.1:8090"


class ErrorDePlataforma(Exception):
    """Algo que quien valida puede entender y resolver."""


class Plataforma:
    def __init__(self, url: str = API):
        partes = urllib.parse.urlsplit(url)
        if partes.scheme != "http" or partes.hostname not in ("127.0.0.1", "localhost"):
            # Va sin cifrar (http): ni la contraseña ni los datos salen de este computador.
            raise ErrorDePlataforma("por ahora solo se usa la plataforma de este computador")
        self._url = url.rstrip("/")
        self._cookies = CookieJar()  # en memoria: la sesión se olvida al terminar
        # Sin proxy: es este mismo computador.
        self._abrir = urllib.request.build_opener(
            urllib.request.ProxyHandler({}), urllib.request.HTTPCookieProcessor(self._cookies)
        ).open

    def entrar(self, usuario: str, clave: str) -> dict:
        """Con el usuario de una persona: sus permisos valen aquí igual que en la web."""
        sesion = self._pedir("POST", "/api/sesion", {"usuario": usuario, "clave": clave})
        if sesion["debeCambiarClave"]:
            raise ErrorDePlataforma(
                "esa contraseña es temporal. Entra primero a la plataforma en el navegador, "
                "escoge la tuya y vuelve aquí"
            )
        return sesion

    def campana(self, nombre: str) -> dict:
        campanas = self._pedir("GET", "/api/campanas")
        iguales = [c for c in campanas if simple(c["nombre"]) == simple(nombre)]
        if len(iguales) != 1:
            problema = "hay más de una campaña llamada" if iguales else "no existe la campaña"
            hay = ", ".join(c["nombre"] for c in campanas) or "ninguna"
            raise ErrorDePlataforma(f'{problema} "{nombre}". Campañas que hay: {hay}')
        return iguales[0]

    def pendientes(self, campana: str, cuantas: int) -> list[dict]:
        return self._pedir(
            "GET", f"/api/campanas/{campana}/validacion/pendientes?cuantas={cuantas}"
        )

    def anotar(self, campana: str, cedula: str, respuesta: Respuesta) -> list[dict]:
        """Devuelve cómo quedaron los registros de esa persona. Queda a nombre de quien entró."""
        datos = {k: v for k, v in respuesta.datos.items() if k != "cedula"}
        return self._pedir(
            "POST",
            f"/api/campanas/{campana}/validacion",
            {
                "cedula": cedula,
                "resultado": respuesta.resultado,
                "novedad": respuesta.novedad,
                **datos,
            },
        )

    def ubicar_puesto(self, campana: str, municipio: str, puesto: str, localidad: str) -> None:
        self._pedir(
            "PUT",
            f"/api/campanas/{campana}/validacion/puestos",
            {"municipio": municipio, "puesto": puesto, "localidad": localidad},
        )

    def _marca(self) -> str:
        """El servidor la entrega en una cookie y exige que vuelva escrita en cada cambio."""
        if not any(c.name == "XSRF-TOKEN" for c in self._cookies):
            with contextlib.suppress(urllib.error.HTTPError):  # sin haber entrado responde 401
                self._abrir(self._url + "/api/sesion", timeout=30).close()
        return next((c.value for c in self._cookies if c.name == "XSRF-TOKEN"), "")

    def _pedir(self, metodo: str, ruta: str, datos: dict | None = None):
        cuerpo = None if datos is None else json.dumps(datos).encode()
        pedido = urllib.request.Request(self._url + ruta, cuerpo, method=metodo)
        pedido.add_header("Content-Type", "application/json")
        try:
            if metodo != "GET":
                pedido.add_header("X-XSRF-TOKEN", self._marca())
            with self._abrir(pedido, timeout=30) as respuesta:
                return json.loads(respuesta.read() or "null")
        except urllib.error.HTTPError as error:
            raise ErrorDePlataforma(_detalle(error)) from error
        except OSError as error:
            raise ErrorDePlataforma(
                f"la plataforma no responde en {self._url}: ¿está encendida?"
            ) from error


def pedir_y_entrar(plataforma: Plataforma) -> None:
    """La contraseña se pide aquí y no en el comando, porque el comando queda en el historial."""
    try:
        usuario = input("Usuario de la plataforma: ")
        clave = getpass("Contraseña (no se ve mientras la escribes): ")
    except EOFError as error:
        raise ErrorDePlataforma(
            "hay que escribir el usuario y la contraseña: abre una terminal y córrelo ahí"
        ) from error
    print(f"Entraste como {plataforma.entrar(usuario, clave)['nombre']}.")


def _detalle(error: urllib.error.HTTPError) -> str:
    try:
        return json.loads(error.read())["detail"]
    except (ValueError, KeyError, TypeError):
        return f"la plataforma respondió con el error {error.code}"
