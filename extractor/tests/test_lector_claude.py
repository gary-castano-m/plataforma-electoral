"""Ninguna prueba sale a internet: las respuestas de Claude están simuladas."""

import base64
import io
import json

import anthropic
import httpx2
import keyring
import pytest
from keyring.backend import KeyringBackend
from PIL import Image

from extractor import clave
from extractor.lector_claude import CUADRO, CUADROS_MAXIMOS, LectorClaude, tamano_util
from extractor.ocr import ErrorDeLector, leer_imagen
from extractor.reglas import Interprete

HOJA = Image.new("RGB", (2550, 3300), "white")


def cliente_falso(responder):
    http = anthropic.DefaultHttpxClient(transport=httpx2.MockTransport(responder))
    return anthropic.Anthropic(api_key="sk-ant-inventada", http_client=http, max_retries=0)


def mensaje(texto, stop_reason="end_turn"):
    return httpx2.Response(
        200,
        json={
            "id": "msg_1",
            "type": "message",
            "role": "assistant",
            "model": "claude-opus-5-6",
            "content": [{"type": "text", "text": texto}],
            "stop_reason": stop_reason,
            "stop_sequence": None,
            "usage": {"input_tokens": 5000, "output_tokens": 1000},
        },
    )


def test_lee_la_hoja_y_lo_dudoso_queda_marcado():
    enviado = {}

    def responder(peticion):
        enviado.update(json.loads(peticion.content))
        personas = [
            {"renglon": 0, "nombre": "Iván Mora", "cedula": ""},
            {"renglon": 1, "nombre": "Ana Ruiz", "cedula": "1900000501"},
            {"renglon": 2, "nombre": "Luz Díaz", "cedula": "19?0000502"},
        ]
        personas = [{"nota": "", "duda": ""} | p for p in personas]
        return mensaje(json.dumps({"personas": personas}))

    lector = LectorClaude(cliente_falso(responder))
    registros = Interprete("prueba").interpretar(leer_imagen(HOJA, lector))

    assert [r.nombre for r in registros] == ["ANA RUIZ", "LUZ DÍAZ"]
    assert registros[0].cedula == "1900000501"
    assert registros[0].lider.upper() == "IVÁN MORA"
    # Una cédula con un dígito dudoso nunca puede salir como lista.
    assert all(r.motivos for r in registros)
    assert lector.gastado_usd == pytest.approx(0.04)

    foto = enviado["messages"][0]["content"][0]["source"]["data"]
    with Image.open(io.BytesIO(base64.b64decode(foto))) as imagen:
        assert imagen.size == tamano_util(2550, 3300)
    assert enviado["output_config"]["format"]["type"] == "json_schema"


@pytest.mark.parametrize("tamano", [(2550, 3300), (3300, 2550), (800, 600), (4000, 300)])
def test_tamano_util(tamano):
    w, h = tamano_util(*tamano)
    assert -(-w // CUADRO) * -(-h // CUADRO) <= CUADROS_MAXIMOS
    assert max(w, h) <= 2576
    assert w / h == pytest.approx(tamano[0] / tamano[1], rel=0.01)


@pytest.mark.parametrize(
    "respuesta",
    [
        mensaje('{"personas": [{"renglon": 1, "nombre": "Ana Ruiz", "ced', "max_tokens"),
        mensaje('{"personas": []}', "refusal"),
        httpx2.Response(401, json={"error": {"type": "authentication_error", "message": "x"}}),
        httpx2.Response(400, json={"error": {"type": "invalid_request_error", "message": "x"}}),
    ],
)
def test_los_errores_se_explican_sin_mostrar_datos(respuesta):
    with pytest.raises(ErrorDeLector) as error:
        LectorClaude(cliente_falso(lambda _: respuesta)).leer_tabla(HOJA)
    assert "Ana" not in str(error.value)
    assert error.value.__suppress_context__ or error.value.__context__ is None


class LlaveroFalso(KeyringBackend):
    priority = 1

    def __init__(self):
        self.guardado = {}

    def get_password(self, service, username):
        return self.guardado.get((service, username))

    def set_password(self, service, username, password):
        self.guardado[service, username] = password


@pytest.fixture
def llavero():
    anterior, falso = keyring.get_keyring(), LlaveroFalso()
    keyring.set_keyring(falso)
    yield falso
    keyring.set_keyring(anterior)


def correr_clave(monkeypatch, escrito, problema=None):
    monkeypatch.setattr("sys.argv", ["clave"])
    monkeypatch.setattr(clave.getpass, "getpass", lambda _: escrito)
    monkeypatch.setattr(clave, "probar_clave", lambda _: problema)
    clave.main()


def test_guarda_la_clave_sin_mostrarla(monkeypatch, llavero, capsys):
    correr_clave(monkeypatch, " sk-ant-inventada\n")
    assert clave.leer_clave() == "sk-ant-inventada"
    assert "sk-ant-inventada" not in capsys.readouterr().out


@pytest.mark.parametrize(("escrito", "problema"), [("\x16", None), ("sk-ant-mala", "No sirve.")])
def test_no_guarda_una_clave_que_no_sirve(monkeypatch, llavero, escrito, problema):
    with pytest.raises(SystemExit, match="No guardé nada"):
        correr_clave(monkeypatch, escrito, problema)
    assert not llavero.guardado


def test_probar_clave():
    rechazo = httpx2.Response(401, json={"error": {"type": "authentication_error", "message": ""}})
    vacia = httpx2.Response(
        200, json={"data": [], "has_more": False, "first_id": None, "last_id": None}
    )
    assert "no aceptó" in clave.probar_clave(cliente_falso(lambda _: rechazo))
    assert clave.probar_clave(cliente_falso(lambda _: vacia)) is None


def test_sin_clave_dice_que_hacer(llavero):
    with pytest.raises(ErrorDeLector, match="extractor.clave"):
        LectorClaude()
