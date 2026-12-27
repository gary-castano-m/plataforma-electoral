"""El informe de una entrega: cuántos registros presentó, cuántos cuentan y por qué.

Ningún total baja sin una razón escrita. Se parte de lo presentado y se resta motivo por motivo
hasta llegar a lo que cuenta; después se dice qué pasó con cada registro.
"""

import re
from collections import Counter, defaultdict
from collections.abc import Iterable
from dataclasses import dataclass
from html import escape
from pathlib import Path

from .modelos import Registro
from .proceso import leer_csv
from .repetidas import DE_OTRO_SUBLIDER, HOJA, REGISTRO, hoja_de, sin_renglon

ARCHIVO = "informe.html"
MESES = [
    "enero", "febrero", "marzo", "abril", "mayo", "junio", "julio",
    "agosto", "septiembre", "octubre", "noviembre", "diciembre",
]  # fmt: skip
CUENTA = "Cuenta"
EN_REVISION = "En revisión"
MAL_ESCRITA = "Mal escrita"


@dataclass
class Resta:
    """Un motivo por el que baja el total, con su explicación."""

    titulo: str
    cantidad: int
    razones: list[str]


def escribir_informe(
    entrega: Path, campana: str, persona: str, archivos: list[dict[str, str]]
) -> Path:
    """`archivos` es el registro de lo que ha llegado (entregas.csv) de esa persona."""
    nuevas = leer_csv(entrega / "cedulas.csv")
    repetidas = leer_csv(entrega / "repetidas.csv")
    mal_escritas = leer_csv(entrega / "mal_escritas.csv")
    pendientes = leer_csv(entrega / "revision.csv")
    # Sin nombre ni cédula no hay un registro: es una hoja o un archivo que no se pudo leer.
    ilegibles = [f for f in pendientes if not f["cedula"] and not f["nombre"]]
    en_revision = [f for f in pendientes if f not in ilegibles]

    copias, sin_contar = _archivos_identicos(entrega, archivos)
    restas = [r for r in (copias, *_restas(repetidas, mal_escritas, en_revision)) if r.cantidad]
    presentados = len(nuevas) + sum(r.cantidad for r in restas)
    detalle = [(f, _que_paso(f)) for f in repetidas]
    detalle += [
        (f, f"{MAL_ESCRITA}: así está en el listado, {_en_linea(f['mal_escrita'])}")
        for f in mal_escritas
    ]
    detalle += [(f, f"{EN_REVISION}: {f['motivo']}") for f in en_revision]
    detalle += [(f, f"{CUENTA}: es la primera vez que lo entrega") for f in nuevas]

    distintas = len(leer_csv(entrega.parent / "acumulado.csv"))
    hasta_hoy, cuantas = _presentado_en_total(entrega, archivos)
    dia = fecha_larga(entrega.name)
    partes = [
        f"<h1>Entrega de {escape(persona)}</h1><p>Campaña: {escape(campana)}. {dia}</p>",
        f'<p class="resumen">Presentó <b>{n_registros(presentados)}</b> y '
        f"{'cuenta' if len(nuevas) == 1 else 'cuentan'} <b>{len(nuevas)}</b>.</p>",
        _tabla_de_restas(presentados, restas, len(nuevas)),
        f"<p>En {'1 entrega' if cuantas == 1 else f'{cuantas} entregas'} ha presentado "
        f"{n_registros(hasta_hoy)} y tiene <b>{distintas}</b> cédulas distintas.</p>",
    ]
    avisos = sin_contar + [f"{_lugar(f)}: {f['motivo']}" for f in ilegibles]
    if avisos:
        partes.append("<h2>Lo que no se pudo contar</h2>" + _lista(avisos))
    if razones := [razon for r in restas for razon in r.razones]:
        partes.append("<h2>Por qué bajó el total</h2>" + _lista(razones))
    if any(f["sublider"] for f, _ in detalle):
        partes.append("<h2>Por sublíder</h2>" + _por_sublider(detalle))
    if detalle:
        partes.append("<h2>Qué pasó con cada registro</h2>" + _tabla_de_detalle(detalle))
    plantilla = Path(__file__).with_name("informe_plantilla.html").read_text("utf-8")
    ruta = entrega / ARCHIVO
    pagina = plantilla.replace("{{TITULO}}", escape(f"{campana}: entrega de {persona}, {dia}"))
    ruta.write_text(pagina.replace("{{CONTENIDO}}", "\n".join(partes)), "utf-8")
    return ruta


def fecha_larga(entrega: str) -> str:
    """De "2026-12-24 (2)" a "24 de diciembre de 2026, entrega 2 del día"."""
    año, mes, dia, _, n = re.fullmatch(r"(\d+)-(\d+)-(\d+)( \((\d+)\))?", entrega).groups()
    fecha = f"{int(dia)} de {MESES[int(mes) - 1]} de {año}"
    return f"{fecha}, entrega {n} del día" if n else fecha


def _restas(
    repetidas: list[dict], mal_escritas: list[dict], en_revision: list[dict]
) -> Iterable[Resta]:
    por_tipo = defaultdict(list)
    for f in repetidas:
        por_tipo[f["repetido"]].append(f)

    hojas = Counter((_hoja(f), sin_renglon(f["ya_estaba"])) for f in por_tipo[HOJA])
    cuantas = "1 hoja repetida" if len(hojas) == 1 else f"{len(hojas)} hojas repetidas"
    razones = [
        f"{hoja} es la misma hoja que ya estaba en {_donde(original)}. "
        f"No se {'cuenta su registro' if n == 1 else f'cuentan sus {n} registros'} otra vez."
        for (hoja, original), n in hojas.items()
    ]
    yield Resta(cuantas, len(por_tipo[HOJA]), razones)

    sueltos = len(por_tipo[REGISTRO])
    razon = f"{n_registros(sueltos)} en hojas nuevas, pero esas personas ya las había entregado."
    yield Resta("Registros sueltos repetidos", sueltos, [razon])

    de_otros = len(por_tipo[DE_OTRO_SUBLIDER])
    razon = f"{n_registros(de_otros)} de personas que antes entregó otro sublíder: cuentan para él."
    yield Resta("Ya los entregó otro sublíder", de_otros, [razon])

    razon = (
        f"{n_registros(len(mal_escritas))} con un número que no puede ser una cédula, y así está "
        "escrito en el listado. No se corrige ni se adivina: falta validarlo en la Registraduría."
    )
    tipos = Counter(_en_linea(f["mal_escrita"]) for f in mal_escritas)
    por_tipo_de_error = [f"Mal escrita, {tipo}: {n}" for tipo, n in tipos.most_common()]
    yield Resta("Cédula mal escrita", len(mal_escritas), [razon, *por_tipo_de_error])

    razon = (
        f"{n_registros(len(en_revision))} con dudas al leer. Todavía no cuentan: "
        "hay que mirarlos en la hoja y confirmarlos."
    )
    motivos = Counter(_motivo_corto(f["motivo"]) for f in en_revision)
    por_motivo = [f"En revisión, {motivo}: {n}" for motivo, n in motivos.most_common()]
    yield Resta("En revisión", len(en_revision), [razon, *por_motivo])


def _motivo_corto(motivo: str) -> str:
    """El primero de los motivos, sin el detalle, para poder agruparlos."""
    corto = motivo.split("; ")[0].split(":")[0].split(" en ")[0]
    return "algo no se distingue bien" if corto == "no es seguro" else corto


def _en_linea(motivo: str) -> str:
    return motivo.replace(":", ",")


def _archivos_identicos(entrega: Path, archivos: list[dict]) -> tuple[Resta, list[str]]:
    """Los archivos que no se leyeron porque son copia exacta de otro que ya se había recibido."""
    total, razones, sin_contar = 0, [], []
    for copia in archivos:
        if copia["estado"] != "repetido" or Path(copia["carpeta"]).name != entrega.name:
            continue
        original = next(
            f for f in archivos if f["huella"] == copia["huella"] and f["estado"] == "nuevo"
        )
        carpeta = entrega.parent / Path(original["carpeta"]).name
        filas = [f for f in _leidos(carpeta) if f["archivo"] == original["archivo"]]
        texto = f"{copia['archivo']} es una copia exacta de {_donde(carpeta.name)}"
        if (carpeta / "cedulas.csv").exists():
            total += len(filas)
            razones.append(f"{texto}. {n_registros(len(filas))} que no se cuentan otra vez.")
        else:
            sin_contar.append(f"{texto}, que aún no se ha terminado de leer.")
    cuantos = len(razones)
    titulo = "1 archivo idéntico" if cuantos == 1 else f"{cuantos} archivos idénticos"
    return Resta(titulo, total, razones), sin_contar


def _leidos(entrega: Path) -> list[dict[str, str]]:
    return [
        f
        for nombre in ("cedulas.csv", "repetidas.csv", "mal_escritas.csv", "revision.csv")
        for f in leer_csv(entrega / nombre)
        if f["cedula"] or f["nombre"]
    ]


def _presentado_en_total(entrega: Path, archivos: list[dict]) -> tuple[int, int]:
    """Lo presentado en todas las entregas ya leídas de esa persona, y cuántas son."""
    carpetas = [entrega.parent / n for n in {Path(f["carpeta"]).name for f in archivos}]
    totales = [len(_leidos(c)) + _archivos_identicos(c, archivos)[0].cantidad for c in carpetas]
    return sum(totales), sum(t > 0 for t in totales)


def _que_paso(fila: dict[str, str]) -> str:
    causa = {
        HOJA: "la hoja está repetida",
        REGISTRO: "ya lo había entregado",
        DE_OTRO_SUBLIDER: "antes lo entregó otro sublíder",
    }[fila["repetido"]]
    return f"No se suma: {causa}. Está en {_donde(fila['ya_estaba'])}"


def _donde(ya_estaba: str) -> str:
    entrega, _, resto = ya_estaba.partition(", ")
    return f"la entrega del {fecha_larga(entrega)}" + (f" ({resto})" if resto else "")


def _hoja(fila: dict[str, str]) -> str:
    registro = Registro(archivo=fila["archivo"], ubicacion=fila["ubicacion"])
    return ", ".join(p for p in hoja_de(registro) if p)


def _lugar(fila: dict[str, str]) -> str:
    return ", ".join(p for p in (fila["archivo"], fila["ubicacion"]) if p)


def n_registros(n: int) -> str:
    return "1 registro" if n == 1 else f"{n} registros"


def _lista(textos: Iterable[str]) -> str:
    return "<ul>" + "".join(f"<li>{escape(t)}</li>" for t in textos) + "</ul>"


def tabla(titulos: list[str], filas: Iterable[Iterable[object]], clase: str) -> str:
    cabeza = "".join(f'<th scope="col">{escape(t)}</th>' for t in titulos)
    cuerpo = "".join(
        "<tr>" + "".join(f"<td>{escape(str(v))}</td>" for v in fila) + "</tr>" for fila in filas
    )
    return (
        f'<div class="ancha"><table class="{clase}"><thead><tr>{cabeza}</tr></thead>'
        f"<tbody>{cuerpo}</tbody></table></div>"
    )


def _tabla_de_restas(presentados: int, restas: list[Resta], cuentan: int) -> str:
    filas = [("Presentó", presentados), *((r.titulo, f"−{r.cantidad}") for r in restas)]
    return tabla(["Concepto", "Registros"], [*filas, ("Cuentan", cuentan)], "cuenta")


def _por_sublider(detalle: list[tuple[dict, str]]) -> str:
    grupos = defaultdict(Counter)
    for fila, que_paso in detalle:
        grupos[fila["sublider"] or "(directo del líder)"][que_paso.split(":")[0]] += 1
    filas = [
        (nombre, c.total(), c["No se suma"], c[MAL_ESCRITA], c[EN_REVISION], c[CUENTA])
        for nombre, c in sorted(grupos.items())
    ]
    titulos = ["Sublíder", "Presentó", "Repetidos", "Mal escritas", EN_REVISION, "Cuentan"]
    return tabla(titulos, filas, "numeros")


def _tabla_de_detalle(detalle: list[tuple[dict, str]]) -> str:
    filas = ((f["nombre"], f["cedula"], _lugar(f), que_paso) for f, que_paso in detalle)
    return tabla(["Nombre", "Cédula", "Dónde está", "Qué pasó"], filas, "detalle")
