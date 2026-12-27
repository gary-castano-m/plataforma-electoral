from datetime import date

import pytest

from extractor.campanas import crear_campana
from extractor.entregas import POR_LEER, cerrar, recibir
from extractor.enviar import ErrorDeEnvio, Plataforma, enviar, partir_ubicacion

LUNES, MARTES = date(2026, 12, 21), date(2026, 12, 22)
HOJA = ["Ana Ruiz;1900000501", "Luz Díaz;45000502", "Hugo Cano;45000503", "Sara León;190000504"]


EDIL = "Edil - Ana Ruiz"


class PlataformaFalsa:
    """Guarda en memoria y, como la de verdad, no lee dos veces el mismo archivo."""

    def __init__(self, falla_en=None):
        self.docs, self.bytes, self.lecturas, self.falla_en = [], {}, {}, falla_en

    def campana(self, nombre):
        self.nombre_campana = nombre
        return "c"

    def lider(self, campana, cadena, crear):
        return "/".join(cadena), []

    def documentos(self, campana, lider):
        return [dict(d) for d in self.docs]

    def archivo(self, campana, documento):
        return self.bytes[documento]

    def subir(self, campana, lider, nombre, dia, contenido):
        repetido = contenido in self.bytes.values()
        doc = {
            "id": len(self.docs), "liderId": lider, "nombre": nombre, "entregadoEl": dia,
            "tamano": len(contenido), "estado": "REPETIDO" if repetido else "POR_LEER",
        }  # fmt: skip
        self.docs.append(doc)
        self.bytes[doc["id"]] = contenido
        return dict(doc)

    def registrar(self, campana, documento, renglones, crear):
        if self.docs[documento]["nombre"] == self.falla_en:
            raise ErrorDeEnvio("se cortó")
        self.docs[documento]["estado"] = "LEIDO"
        self.lecturas[self.docs[documento]["nombre"]] = renglones
        n = len(renglones)
        return {
            "documento": dict(self.docs[documento]), "sublideresCreados": [],
            "confirmados": n, "porRevisar": 0, "malEscritos": 0, "descartados": 0,
        }  # fmt: skip


def entregar(raiz, dia, **archivos):
    crear_campana(raiz, EDIL, POR_LEER)
    carpeta = raiz / POR_LEER / EDIL / "Juan Mora"
    carpeta.mkdir(parents=True, exist_ok=True)
    for nombre, filas in archivos.items():
        (carpeta / f"{nombre}.csv").write_text("Nombre;Cédula\n" + "\n".join(filas), "utf-8")
    recibido = recibir(raiz, dia)
    for entrega in recibido.entregas:
        cerrar(raiz, entrega)
    return recibido.entregas[0]


def test_cada_registro_va_con_su_archivo_y_su_resultado(tmp_path):
    p = PlataformaFalsa()
    enviar(tmp_path, entregar(tmp_path, LUNES, h1=HOJA, vacio=[]), p)
    assert p.nombre_campana == EDIL  # sale de la carpeta, no se escribe a mano
    assert p.docs[0]["liderId"] == "Juan Mora"
    enviados = p.lecturas["h1.csv"]
    assert [(r["resultado"], r["cedula"], r["renglon"]) for r in enviados] == [
        ("LISTO", "1900000501", 2),
        ("LISTO", "45000502", 3),
        ("LISTO", "45000503", 4),
        ("MAL_ESCRITO", "190000504", 5),
    ]
    assert p.lecturas["vacio.csv"] == []  # sin registros, pero queda leído
    assert p.docs[0]["entregadoEl"] == "2026-12-21"


def test_lo_repetido_va_como_repetido_y_dice_donde_estaba(tmp_path):
    p = PlataformaFalsa()
    enviar(tmp_path, entregar(tmp_path, LUNES, h1=HOJA), p)
    martes = entregar(tmp_path, MARTES, otra=[*HOJA, ""], copia=HOJA, nueva=["Iván Toro;45000509"])
    enviado = enviar(tmp_path, martes, p)
    assert {r["resultado"] for r in p.lecturas["otra.csv"]} == {"REPETIDO"}
    assert p.lecturas["otra.csv"][0]["motivo"].startswith("2026-12-21, h1.csv")
    assert enviado.avisos == ["copia.csv: es una copia exacta, no se cuenta otra vez"]


def test_si_se_corta_la_segunda_vez_sigue_donde_quedo(tmp_path):
    entrega = entregar(tmp_path, LUNES, h1=HOJA[:2], h2=HOJA[2:])
    p = PlataformaFalsa(falla_en="h2.csv")
    with pytest.raises(ErrorDeEnvio):
        enviar(tmp_path, entrega, p)
    p.falla_en = None
    enviado = enviar(tmp_path, entrega, p)
    assert len(p.docs) == 2  # no se subió otra vez
    assert enviado.totales["confirmados"] == 2
    assert enviado.avisos == ["h1.csv: la plataforma ya tenía sus registros"]
    enviar(tmp_path, entrega, p)
    assert len(p.docs) == 2


def test_una_entrega_sin_cerrar_no_se_envia(tmp_path):
    (tmp_path / EDIL / "Juan Mora" / "2026-12-21").mkdir(parents=True)
    with pytest.raises(ErrorDeEnvio, match="cerrarla"):
        enviar(tmp_path, tmp_path / EDIL / "Juan Mora" / "2026-12-21", PlataformaFalsa())


@pytest.mark.parametrize(
    "url", ["http://ejemplo.com", "http://192.168.1.5:8090", "ftp://localhost"]
)
def test_los_datos_no_salen_de_este_computador(url):
    with pytest.raises(ErrorDeEnvio, match="este computador"):
        Plataforma(url)


@pytest.mark.parametrize(
    ("ubicacion", "partes"),
    [
        ("página 4, renglón 10", (4, 10)),
        ("foto, renglón 3", (None, 3)),
        ("pestaña Hoja 1, fila 7", (None, 7)),
        ("tabla 2, fila 5", (None, 5)),
        ("línea 2", (None, 2)),
        ("página 3", (3, None)),
        ("", (None, None)),
    ],
)
def test_partir_ubicacion(ubicacion, partes):
    assert partir_ubicacion(ubicacion) == partes
