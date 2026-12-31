"""Lleva una entrega ya cerrada a la plataforma: cada archivo y los registros que se leyeron de él.

    python -m extractor.enviar Listados "Listados/Edil - Ana Ruiz/Marta Gómez/2026-12-24"

Pide el usuario y la contraseña de la plataforma.
La campaña sale de la carpeta. La primera vez debe llamarse igual en la plataforma, y queda anotado
cuál es en campana.json. Desde ahí se reconoce aunque allá le cambien el nombre.
Se puede repetir sin miedo. Antes de subir un archivo se mira si la plataforma ya lo tiene, así que
si algo se corta a la mitad, la segunda vez sigue donde quedó.
"""

import argparse
import contextlib
import json
import re
import urllib.error
import urllib.parse
import urllib.request
from collections import Counter
from collections.abc import Iterator
from dataclasses import dataclass, field
from getpass import getpass
from http.cookiejar import CookieJar
from pathlib import Path

from .campanas import carpeta_de_campana
from .directorio import nombre_y_codigo
from .entregas import CARPETA_DE_ENTREGA
from .proceso import leer_csv
from .reglas import normalizar

ENLACE = "campana.json"
API = "http://127.0.0.1:8090"
RESULTADOS = {
    "cedulas.csv": ("LISTO", None),
    "revision.csv": ("DUDOSO", "motivo"),
    "mal_escritas.csv": ("MAL_ESCRITO", "mal_escrita"),
    "repetidas.csv": ("REPETIDO", "ya_estaba"),
}
CUENTAS = ("confirmados", "porRevisar", "malEscritos", "descartados")


class ErrorDeEnvio(Exception):
    """Algo que quien envía puede entender y resolver."""


@dataclass
class Enviado:
    totales: Counter = field(default_factory=Counter)
    creados: list[str] = field(default_factory=list)
    avisos: list[str] = field(default_factory=list)


class Plataforma:
    """Lo que se le pide a la API."""

    def __init__(self, url: str = API):
        partes = urllib.parse.urlsplit(url)
        if partes.scheme != "http" or partes.hostname not in ("127.0.0.1", "localhost"):
            # Va sin cifrar (http): ni la contraseña ni los datos salen de este computador.
            raise ErrorDeEnvio("por ahora solo se puede enviar a la plataforma de este computador")
        self.url = url.rstrip("/")
        self._cookies = CookieJar()  # en memoria: la sesión se olvida al terminar
        # Sin proxy: es este mismo computador.
        self._abrir = urllib.request.build_opener(
            urllib.request.ProxyHandler({}), urllib.request.HTTPCookieProcessor(self._cookies)
        ).open

    def entrar(self, usuario: str, clave: str) -> dict:
        """Con el usuario de una persona: sus permisos valen aquí igual que en la web."""
        sesion = self._json("POST", "/api/sesion", {"usuario": usuario, "clave": clave})
        if sesion["debeCambiarClave"]:
            raise ErrorDeEnvio(
                "esa contraseña es temporal. Entra primero a la plataforma en el navegador, "
                "escoge la tuya y vuelve aquí"
            )
        return sesion

    def campana(self, nombre: str, conocida: str | None = None) -> dict:
        """La de ese nombre, o la que ya se conocía aunque ahora se llame distinto."""
        campanas = self._json("GET", "/api/campanas")
        if conocida:
            encontrada = next((c for c in campanas if c["id"] == conocida), None)
            if not encontrada:
                raise ErrorDeEnvio(
                    f'"{nombre}" ya no está en la plataforma, o tu usuario no llega a ella. '
                    f"Si se creó de nuevo, borra {ENLACE} de su carpeta y repite"
                )
            return encontrada
        iguales = [c for c in campanas if normalizar(c["nombre"]) == normalizar(nombre)]
        if len(iguales) != 1:
            problema = "hay más de una campaña llamada" if iguales else "no existe la campaña"
            hay = ", ".join(c["nombre"] for c in campanas) or "ninguna"
            raise ErrorDeEnvio(f'{problema} "{nombre}". Campañas que hay: {hay}')
        return iguales[0]

    def lider(self, campana: str, cadena: tuple[str, ...], crear: bool) -> tuple[str, list[str]]:
        """El último de "Marta Gómez / Pedro Ruiz", y los que hubo que crear para llegar a él."""
        ruta = f"/api/campanas/{campana}/lideres"
        lideres = self._json("GET", ruta)
        padre, creados = None, []
        for carpeta in cadena:
            nombre, codigo = nombre_y_codigo(carpeta)
            if codigo:
                padre = _con_codigo(lideres, codigo, padre)
                continue
            iguales = [
                x
                for x in lideres
                if x["liderPadreId"] == padre and normalizar(x["nombre"]) == normalizar(nombre)
            ]
            if len(iguales) > 1:
                raise ErrorDeEnvio(f'hay más de un líder llamado "{nombre}"')
            if not iguales:
                if not crear:
                    raise ErrorDeEnvio(
                        f'"{nombre}" no está en la campaña. Revisa el nombre o usa --crear'
                    )
                iguales = [self._json("POST", ruta, {"nombre": nombre, "liderPadreId": padre})]
                creados.append(nombre)
            padre = iguales[0]["id"]
        return padre, creados

    def documentos(self, campana: str, lider: str) -> Iterator[dict]:
        pagina = 0
        while grupo := self._json(
            "GET", f"/api/campanas/{campana}/documentos?liderId={lider}&pagina={pagina}&tamano=200"
        ):
            yield from grupo
            pagina += 1

    def archivo(self, campana: str, documento: str) -> bytes:
        return self._pedir("GET", f"/api/campanas/{campana}/documentos/{documento}/archivo")

    def subir(self, campana: str, lider: str, nombre: str, dia: str, contenido: bytes) -> dict:
        datos = urllib.parse.urlencode({"nombre": nombre, "entregadoEl": dia})
        ruta = f"/api/campanas/{campana}/lideres/{lider}/documentos?{datos}"
        return json.loads(self._pedir("POST", ruta, contenido, "application/octet-stream"))

    def registrar(self, campana: str, documento: str, renglones: list[dict], crear: bool) -> dict:
        ruta = f"/api/campanas/{campana}/documentos/{documento}/lectura"
        ruta += f"?crearSublideres={'true' if crear else 'false'}"
        return self._json("POST", ruta, {"renglones": renglones})

    def _json(self, metodo: str, ruta: str, datos: dict | None = None):
        cuerpo = None if datos is None else json.dumps(datos).encode()
        return json.loads(self._pedir(metodo, ruta, cuerpo, "application/json"))

    def _marca(self) -> str:
        """El servidor la entrega en una cookie y exige que vuelva escrita en cada cambio."""
        if not any(c.name == "XSRF-TOKEN" for c in self._cookies):
            with contextlib.suppress(urllib.error.HTTPError):  # sin haber entrado responde 401
                self._abrir(self.url + "/api/sesion", timeout=30).close()
        return next((c.value for c in self._cookies if c.name == "XSRF-TOKEN"), "")

    def _pedir(self, metodo: str, ruta: str, cuerpo: bytes | None = None, tipo: str = "") -> bytes:
        pedido = urllib.request.Request(self.url + ruta, cuerpo, method=metodo)
        if cuerpo is not None:
            pedido.add_header("Content-Type", tipo)
        try:
            if metodo != "GET":
                pedido.add_header("X-XSRF-TOKEN", self._marca())
            with self._abrir(pedido, timeout=120) as respuesta:
                return respuesta.read()
        except urllib.error.HTTPError as error:
            raise ErrorDeEnvio(_explicar(error)) from error
        except OSError as error:  # incluye URLError: no hay nadie escuchando
            raise ErrorDeEnvio(
                f"la plataforma no responde en {self.url}: ¿está encendida?"
            ) from error


def enviar(raiz: Path, entrega: Path, plataforma: Plataforma, crear: bool = False) -> Enviado:
    base = carpeta_de_campana(raiz, entrega)
    if not (entrega / "cedulas.csv").exists():
        raise ErrorDeEnvio(f"{entrega.name} no se ha terminado de leer: primero hay que cerrarla")
    dia = CARPETA_DE_ENTREGA.fullmatch(entrega.name)[1]
    renglones = _renglones_por_archivo(entrega)
    originales = _archivos(entrega / "originales")
    if perdidos := set(renglones) - set(originales):
        raise ErrorDeEnvio(f"hay registros de un archivo que no está: {min(perdidos)}")

    enviado = Enviado()
    campana = _campana_de(base, plataforma, enviado)
    cadena = entrega.parent.relative_to(base).parts
    lider, enviado.creados = plataforma.lider(campana, cadena, crear)
    # Los del líder y también los de sus sublíderes: solo sirven los suyos.
    ya_estan = [d for d in plataforma.documentos(campana, lider) if d["liderId"] == lider]

    for nombre, ruta in originales.items():
        contenido = ruta.read_bytes()
        documento = _buscar(plataforma, campana, ya_estan, contenido)
        if not documento:
            documento = plataforma.subir(campana, lider, ruta.name, dia, contenido)
        if documento["estado"] != "POR_LEER":
            enviado.avisos.append(f"{nombre}: la plataforma ya tenía sus registros")
            continue
        enviados = renglones.get(nombre, [])
        respuesta = plataforma.registrar(campana, documento["id"], enviados, crear)
        ya_estan.append(respuesta["documento"])
        enviado.creados += respuesta["sublideresCreados"]
        recibidos = {c: respuesta[c] for c in CUENTAS}
        enviado.totales.update(recibidos)
        if sum(recibidos.values()) != len(enviados):
            enviado.avisos.append(
                f"{nombre}: se enviaron {len(enviados)} y quedaron {sum(recibidos.values())}"
            )

    # Las copias exactas también se suben: la plataforma las reconoce y las explica.
    for nombre, ruta in _archivos(entrega / "repetidos").items():
        if any(
            d["estado"] == "REPETIDO" and (d["nombre"], d["entregadoEl"]) == (ruta.name, dia)
            for d in ya_estan
        ):
            continue
        documento = plataforma.subir(campana, lider, ruta.name, dia, ruta.read_bytes())
        if documento["estado"] == "REPETIDO":
            enviado.avisos.append(f"{nombre}: es una copia exacta, no se cuenta otra vez")
        else:
            enviado.avisos.append(
                f"{nombre}: es copia de una entrega que aún no se ha enviado. Envía también esa"
            )
    return enviado


def _campana_de(base: Path, plataforma: Plataforma, enviado: Enviado) -> str:
    enlace = base / ENLACE
    conocida = json.loads(enlace.read_text("utf-8"))["id"] if enlace.exists() else None
    campana = plataforma.campana(base.name, conocida)
    if not conocida:
        enlace.write_text(json.dumps({"id": campana["id"]}), "utf-8")
    elif normalizar(campana["nombre"]) != normalizar(base.name):
        enviado.avisos.append(f'en la plataforma esta campaña ahora se llama "{campana["nombre"]}"')
    return campana["id"]


def _con_codigo(lideres: list[dict], codigo: str, padre: str | None) -> str:
    """El código manda sobre el nombre. Si no cuadra, se pregunta: pudieron unirlo o separarlo."""
    encontrado = next((x for x in lideres if x.get("codigo") == codigo), None)
    if not encontrado:
        raise ErrorDeEnvio(
            f"nadie en la campaña tiene el código {codigo}. "
            "Pudo cambiar al unir o separar líderes: revisa cuál es antes de enviar"
        )
    if encontrado["liderPadreId"] != padre:
        raise ErrorDeEnvio(
            f"en la plataforma, {codigo} está debajo de otra persona. Revisa la carpeta"
        )
    return encontrado["id"]


def _buscar(
    plataforma: Plataforma, campana: str, documentos: list[dict], contenido: bytes
) -> dict | None:
    """El mismo archivo, si ya está en la plataforma. Primero el que falta por leer."""
    iguales = [
        d
        for d in documentos
        if d["estado"] in ("POR_LEER", "LEIDO")
        and d["tamano"] == len(contenido)
        and plataforma.archivo(campana, d["id"]) == contenido
    ]
    return min(iguales, key=lambda d: d["estado"] != "POR_LEER", default=None)


def _archivos(carpeta: Path) -> dict[str, Path]:
    if not carpeta.is_dir():
        return {}
    return {r.relative_to(carpeta).as_posix(): r for r in sorted(carpeta.rglob("*")) if r.is_file()}


def _renglones_por_archivo(entrega: Path) -> dict[str, list[dict]]:
    renglones: dict[str, list[dict]] = {}
    for csv, (resultado, columna_motivo) in RESULTADOS.items():
        for fila in leer_csv(entrega / csv):
            fila = {c: _sin_apostrofo(v or "") for c, v in fila.items()}
            if not fila["cedula"] and not fila["nombre"]:
                continue  # una hoja o un archivo que no se pudo leer: no es un registro
            hoja, renglon = partir_ubicacion(fila["ubicacion"])
            motivo = fila[columna_motivo][:500] if columna_motivo else None
            renglones.setdefault(fila["archivo"], []).append(
                {
                    "resultado": resultado,
                    "cedula": fila["cedula"] or None,
                    "nombre": fila["nombre"],
                    "puestoReportado": fila["puesto"] or None,
                    "sublider": fila["sublider"] or None,
                    "hoja": hoja,
                    "renglon": renglon,
                    "motivo": motivo,
                }
            )
    for del_archivo in renglones.values():
        del_archivo.sort(key=lambda r: (r["hoja"] or 0, r["renglon"] or 0))
    return renglones


def partir_ubicacion(ubicacion: str) -> tuple[int | None, int | None]:
    """De "página 4, renglón 10" a (4, 10)."""
    hoja = re.search(r"\b(?:página|imagen) (\d+)", ubicacion)
    renglon = re.search(r"\b(?:renglón|fila|línea|párrafo|persona) (\d+)$", ubicacion)
    return (int(hoja[1]) if hoja else None, int(renglon[1]) if renglon else None)


def _sin_apostrofo(valor: str) -> str:
    """Quita el que se pone en los CSV para que Excel no ejecute fórmulas."""
    return valor[1:] if re.match(r"'[=+\-@]", valor) else valor


def pedir_y_entrar(plataforma: Plataforma) -> None:
    """La contraseña se pide aquí y no en el comando, porque el comando queda en el historial."""
    try:
        usuario = input("Usuario de la plataforma: ")
        clave = getpass("Contraseña (no se ve mientras la escribes): ")
    except EOFError as error:
        raise ErrorDeEnvio(
            "hay que escribir el usuario y la contraseña: abre una terminal y córrelo ahí"
        ) from error
    print(f"Entraste como {plataforma.entrar(usuario, clave)['nombre']}.")


def _explicar(error: urllib.error.HTTPError) -> str:
    try:
        detalle = json.loads(error.read()).get("detail")
    except (ValueError, AttributeError):
        detalle = None
    detalle = detalle or f"la plataforma respondió con el error {error.code}"
    if error.code == 401 and not error.url.endswith("/api/sesion"):
        detalle += " Lo que ya se envió quedó guardado: repite el comando y sigue donde quedó."
    return detalle


def main() -> None:
    parser = argparse.ArgumentParser(prog="extractor.enviar", description=__doc__)
    parser.add_argument("raiz", type=Path, help="la carpeta Listados")
    parser.add_argument("entrega", type=Path, help="la carpeta de una entrega ya cerrada")
    parser.add_argument(
        "--crear", action="store_true", help="crea los líderes y sublíderes que no existan"
    )
    parser.add_argument("--api", default=API)
    args = parser.parse_args()
    try:
        plataforma = Plataforma(args.api)
        pedir_y_entrar(plataforma)
        enviado = enviar(args.raiz.resolve(), args.entrega.resolve(), plataforma, args.crear)
    except (ErrorDeEnvio, OSError, ValueError) as error:
        parser.error(str(error))
    t = enviado.totales
    print(
        f"Registros enviados: {t.total()}. Confirmados: {t['confirmados']}. "
        f"Por revisar: {t['porRevisar']}. Mal escritos: {t['malEscritos']}. "
        f"Descartados por repetidos sin cédula: {t['descartados']}."
    )
    if enviado.creados:
        print(f"Líderes y sublíderes creados: {', '.join(enviado.creados)}")
    for aviso in enviado.avisos:
        print(aviso)


if __name__ == "__main__":
    main()
