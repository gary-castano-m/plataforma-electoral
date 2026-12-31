"""Entrar a la plataforma, contra un servidor de mentira que exige lo mismo que el de verdad."""

import json
import threading
from http.server import BaseHTTPRequestHandler, HTTPServer

import pytest

from extractor.enviar import ErrorDeEnvio, Plataforma, pedir_y_entrar

CLAVE = "azul-marino-42"


class Servidor(BaseHTTPRequestHandler):
    abierta, temporal = False, False

    def do_GET(self):
        if self.path == "/api/sesion":
            return self.responder(401, {"detail": "Entra."}, "XSRF-TOKEN=antes; Path=/")
        if not type(self).abierta or "SESION=s1" not in self.headers.get("Cookie", ""):
            return self.responder(401, {"detail": "Tu sesión terminó. Entra otra vez."})
        self.responder(200, [{"id": "c", "nombre": "Ensayo"}])

    def do_POST(self):
        datos = json.loads(self.rfile.read(int(self.headers["Content-Length"])))
        marca = self.headers.get("X-XSRF-TOKEN")
        if not marca or f"XSRF-TOKEN={marca}" not in self.headers.get("Cookie", ""):
            return self.responder(403, {"detail": "falta la marca"})
        if self.path != "/api/sesion":
            return self.responder(200, {"marca": marca})
        if datos != {"usuario": "ana", "clave": CLAVE}:
            return self.responder(401, {"detail": "El usuario o la contraseña no son correctos."})
        type(self).abierta = True
        sesion = {"nombre": "Ana Prueba", "debeCambiarClave": self.temporal}
        self.responder(200, sesion, "SESION=s1; Path=/; HttpOnly", "XSRF-TOKEN=despues; Path=/")

    def responder(self, codigo, datos, *cookies):
        self.send_response(codigo)
        for cookie in cookies:
            self.send_header("Set-Cookie", cookie)
        self.end_headers()
        self.wfile.write(json.dumps(datos).encode())

    def log_message(self, *_):
        pass


@pytest.fixture
def servidor():
    clase = type("Este", (Servidor,), {})
    with HTTPServer(("127.0.0.1", 0), clase) as http:
        threading.Thread(target=http.serve_forever, daemon=True).start()
        clase.url = f"http://127.0.0.1:{http.server_port}"
        yield clase
        http.shutdown()


def test_entra_y_despues_puede_pedir_y_cambiar_cosas(servidor):
    plataforma = Plataforma(servidor.url)
    with pytest.raises(ErrorDeEnvio, match="Tu sesión terminó"):
        plataforma.campana("Ensayo")
    plataforma.entrar("ana", CLAVE)
    assert plataforma.campana("Ensayo")["id"] == "c"
    # Al entrar, el servidor cambia la marca: se usa la nueva.
    assert plataforma._json("POST", "/api/algo", {}) == {"marca": "despues"}


def test_con_otra_clave_no_entra(servidor):
    with pytest.raises(ErrorDeEnvio, match="no son correctos"):
        Plataforma(servidor.url).entrar("ana", "otra")


def test_con_la_clave_temporal_manda_a_escoger_la_propia(servidor):
    servidor.temporal = True
    with pytest.raises(ErrorDeEnvio, match="temporal"):
        Plataforma(servidor.url).entrar("ana", CLAVE)


def test_sin_nadie_que_escriba_lo_explica(servidor, monkeypatch):
    def nadie(_):
        raise EOFError

    monkeypatch.setattr("builtins.input", nadie)
    with pytest.raises(ErrorDeEnvio, match="abre una terminal"):
        pedir_y_entrar(Plataforma(servidor.url))


def test_si_la_sesion_se_vence_a_mitad_dice_que_repita(servidor):
    plataforma = Plataforma(servidor.url)
    plataforma.entrar("ana", CLAVE)
    servidor.abierta = False
    with pytest.raises(ErrorDeEnvio, match="sigue donde quedó"):
        plataforma.campana("Ensayo")
