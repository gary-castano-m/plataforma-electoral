"""Alerta roja: un líder, un sublíder o una cédula en dos campañas para la misma elección.

    python -m extractor.alertas Listados

Es solo para quien administra. No va en el informe de ninguna campaña, porque ese puede llegar al
candidato y le mostraría datos de su rival. No descuenta nada: avisa, y una persona decide.
"""

import argparse
from collections import Counter, defaultdict
from collections.abc import Iterator
from html import escape
from itertools import groupby
from pathlib import Path

from .campanas import campanas, cargo_de
from .directorio import LEIDOS, nombre_y_codigo, sin_codigo
from .informe import fecha_larga, n_registros, tabla
from .proceso import leer_csv
from .reglas import normalizar

ARCHIVO = "alertas.html"


def revisar(raiz: Path) -> str:
    """Escribe alertas.html y devuelve el aviso, o nada si no hay alertas."""
    ruta = raiz / ARCHIVO
    partes, personas, cedulas = [], 0, 0
    por_cargo = groupby(sorted(campanas(raiz), key=cargo_de), key=cargo_de)
    for cargo, grupo in por_cargo:
        rivales = list(grupo)
        if not cargo or len(rivales) < 2:
            continue
        lideres = _lideres_en_varias({c: _personas(raiz / c) for c in rivales})
        mismas = _en_varias({c: _cedulas(raiz / c) for c in rivales})
        personas += len(lideres)
        cedulas += len(mismas)
        if not lideres and not mismas:
            continue
        partes.append(f"<h2>{escape(cargo)}: {escape(' y '.join(rivales))}</h2>")
        if cargo == "Edil":
            partes.append("<p>Si son de localidades distintas, no compiten entre sí.</p>")
        if lideres:
            filas = (
                (d["nombre"], campana, _cuantos(d))
                for apariciones in lideres.values()
                for campana, d in apariciones.items()
            )
            partes.append("<h3>Líderes y sublíderes en más de una</h3>")
            partes.append(
                "<p>Se comparan por el código, si las dos carpetas lo tienen, o por el nombre: "
                "confirma que sea la misma persona.</p>"
            )
            partes.append(tabla(["Nombre", "Campaña", "Entregó"], filas, "detalle"))
        if mismas:
            filas = (
                (cedula, f["nombre"], campana, f["quien"], fecha_larga(f["entrega"]))
                for cedula, apariciones in mismas.items()
                for campana, f in apariciones.items()
            )
            partes.append("<h3>Cédulas en más de una</h3>")
            titulos = ["Cédula", "Nombre", "Campaña", "Quién la entregó", "Entrega"]
            partes.append(tabla(titulos, filas, "detalle"))
    if not partes:
        ruta.unlink(missing_ok=True)
        return ""
    aviso = (
        f"ALERTA ROJA. En dos campañas para la misma elección: "
        f"{personas} {'líder o sublíder' if personas == 1 else 'líderes o sublíderes'} y "
        f"{cedulas} {'cédula' if cedulas == 1 else 'cédulas'}"
    )
    plantilla = Path(__file__).with_name("informe_plantilla.html").read_text("utf-8")
    encabezado = (
        f'<h1 style="background:#b3261e;color:#fff;padding:12px 16px">{aviso}</h1>'
        "<p>Solo para quien administra: no se comparte con ninguna campaña. "
        "Nada se ha descontado. Las cédulas en revisión o mal escritas no se comparan todavía.</p>"
    )
    pagina = plantilla.replace("{{TITULO}}", "Alerta roja: dos campañas, la misma elección")
    ruta.write_text(pagina.replace("{{CONTENIDO}}", "\n".join([encabezado, *partes])), "utf-8")
    return f"{aviso}. Detalle: {ruta}"


def _en_varias(por_campana: dict[str, dict[str, dict]]) -> dict[str, dict[str, dict]]:
    """De cada clave, en qué campañas está. Solo las que están en más de una."""
    donde = defaultdict(dict)
    for campana, datos in por_campana.items():
        for clave, dato in datos.items():
            donde[clave][campana] = dato
    return {clave: d for clave, d in sorted(donde.items()) if len(d) > 1}


def _lideres_en_varias(por_campana: dict[str, dict[str, dict]]) -> dict[str, dict[str, dict]]:
    """Por nombre, salvo que los códigos digan que son distintos; y por código, aunque se escriban
    distinto."""
    por_nombre = {
        nombre: apariciones
        for nombre, apariciones in _en_varias(por_campana).items()
        if not _son_distintos([d["codigos"] for d in apariciones.values()])
    }
    por_codigo = _en_varias(
        {
            campana: {codigo: d for d in personas.values() for codigo in d["codigos"]}
            for campana, personas in por_campana.items()
        }
    )
    return por_nombre | {
        codigo: apariciones
        for codigo, apariciones in por_codigo.items()
        if len({normalizar(d["nombre"]) for d in apariciones.values()}) > 1
    }


def _son_distintos(codigos: list[set[str]]) -> bool:
    return all(codigos) and len(set.union(*codigos)) == sum(map(len, codigos))


def _personas(base: Path) -> dict[str, dict]:
    """Quién ha entregado, desde que llega el archivo y aunque falte leerlo.

    Lo de un sublíder también es de los líderes que tiene arriba.
    """
    personas = {}
    for entrega in _entregas(base):
        cadena = entrega.parent.relative_to(base).parts
        filas = [f for nombre in LEIDOS for f in leer_csv(entrega / nombre)]
        filas = [f for f in filas if f["cedula"] or f["nombre"]]
        cuantos = Counter({nombre: len(filas) for nombre in cadena})
        en_la_carpeta = {normalizar(sin_codigo(n)) for n in cadena}
        for f in filas:
            if f["sublider"] and normalizar(f["sublider"]) not in en_la_carpeta:
                cuantos[f["sublider"]] += 1
        sin_leer = not (entrega / "cedulas.csv").exists() and (entrega / "trabajo").is_dir()
        for nombre, n in cuantos.items():
            nombre, codigo = nombre_y_codigo(nombre)
            nueva = {"nombre": nombre, "codigos": set(), "registros": 0, "sin_leer": 0}
            persona = personas.setdefault(normalizar(nombre), nueva)
            persona["codigos"] |= {codigo} - {""}
            persona["registros"] += n
            persona["sin_leer"] += sin_leer
    return personas


def _cuantos(persona: dict) -> str:
    texto = n_registros(persona["registros"])
    faltan = persona["sin_leer"]
    return texto + (
        f" y {faltan} {'entrega' if faltan == 1 else 'entregas'} sin leer" * bool(faltan)
    )


def _cedulas(base: Path) -> dict[str, dict]:
    """Cada cédula que cuenta, con quién la entregó primero."""
    cedulas = {}
    for entrega in sorted(_entregas(base), key=lambda r: r.name):
        cadena = [sin_codigo(n).upper() for n in entrega.parent.relative_to(base).parts]
        for f in leer_csv(entrega / "cedulas.csv"):
            de_la_hoja = [f["sublider"]] if f["sublider"] not in ("", *cadena) else []
            quien = " / ".join(cadena + de_la_hoja)
            dato = {"nombre": f["nombre"], "quien": quien, "entrega": entrega.name}
            cedulas.setdefault(f["cedula"], dato)
    return cedulas


def _entregas(base: Path) -> Iterator[Path]:
    """Las carpetas de fecha que anotó el registro de la campaña."""
    for carpeta in sorted({f["carpeta"] for f in leer_csv(base / "entregas.csv")}):
        yield base / carpeta


def main() -> None:
    parser = argparse.ArgumentParser(prog="extractor.alertas", description=__doc__)
    parser.add_argument("raiz", type=Path, help="la carpeta Listados")
    print(revisar(parser.parse_args().raiz.resolve()) or "Sin alertas.")


if __name__ == "__main__":
    main()
