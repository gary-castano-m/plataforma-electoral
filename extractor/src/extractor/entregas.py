"""La ventanilla y el archivo: quién entregó qué, para qué campaña y qué día.

    python -m extractor.entregas campana Listados "Edil - Ana Ruiz"     crea una campaña
    python -m extractor.entregas recibir Listados      archiva lo que haya en "Por leer"
    (Claude hace las lecturas: ver .claude/skills/leer-listados/SKILL.md)
    python -m extractor.entregas cerrar Listados "Listados/Edil - Ana Ruiz/Marta Gómez/2026-12-24"

En "Por leer" hay una carpeta por campaña; adentro, una por líder, y adentro, si hace falta, las de
sus sublíderes. Cada entrega queda aparte y no se mezcla ni se borra: una cédula repetida le cuenta
a quien la entregó primero, y la fecha es la prueba.
"""

import argparse
import csv
import hashlib
import json
import re
import shutil
from collections.abc import Collection, Iterator
from dataclasses import dataclass, field
from datetime import date, datetime
from pathlib import Path

from . import alertas
from .campanas import buscar_campana, campanas, carpeta_de_campana, crear_campana
from .directorio import parecidos, sin_codigo
from .informe import escribir_informe
from .lote import cruzar, preparar
from .modelos import Registro
from .proceso import escribir_csv, escribir_resultados, leer_csv
from .reglas import normalizar, parecido, revisar_cedula
from .repetidas import HOJA, Previo, hoja_de, marcar_repetidas, sin_renglon

POR_LEER = "Por leer"
REGISTRO = "entregas.csv"
COLUMNAS_REGISTRO = ["fecha", "hora", "persona", "archivo", "estado", "carpeta", "huella"]
COLUMNAS_ACUMULADO = [
    "cedula", "nombre", "lider", "sublider", "primera_entrega", "veces", "archivo", "ubicacion"
]  # fmt: skip
CARPETA_DE_ENTREGA = re.compile(r"(\d{4}-\d{2}-\d{2})(?: \((\d+)\))?")
A_MEDIAS = (".tmp", ".part", ".crdownload")  # descargas sin terminar


@dataclass
class Recibido:
    entregas: list[Path] = field(default_factory=list)
    repetidos: list[str] = field(default_factory=list)
    sin_campana: list[str] = field(default_factory=list)
    sin_lider: list[str] = field(default_factory=list)
    por_confirmar: list[str] = field(default_factory=list)
    en_otra_campana: list[str] = field(default_factory=list)
    alerta: str = ""


def recibir(raiz: Path, fecha: date | None = None, nuevos: Collection[str] = ()) -> Recibido:
    """Mueve lo que hay en "Por leer" al archivo de su campaña y su líder, listo para leer.

    Si un nombre se parece al de alguien que ya entregó, no se mueve: hay que preguntar si es la
    misma persona. `nuevos` son los nombres que ya se confirmó que son de alguien más.
    """
    confirmados = {normalizar(n) for n in nuevos}
    ventanilla = raiz / POR_LEER
    ventanilla.mkdir(parents=True, exist_ok=True)
    ahora = datetime.now()
    dia = (fecha or ahora.date()).isoformat()
    recibido = Recibido()
    # Cada campaña lleva su propio registro: qué archivos ha entregado cada persona.
    registros = {c: leer_csv(raiz / c / REGISTRO) for c in campanas(raiz)}
    ya_entregados = {
        (c, f["persona"], f["huella"]) for c, filas in registros.items() for f in filas
    }

    for carpeta in [ventanilla, *sorted(r for r in ventanilla.rglob("*") if r.is_dir())]:
        archivos = [r for r in sorted(carpeta.iterdir()) if r.is_file() and not _ignorar(r)]
        nombres = carpeta.relative_to(ventanilla).parts
        if not archivos:
            continue
        campana = buscar_campana(raiz, nombres[0]) if nombres else None
        if not campana or len(nombres) < 2:
            sueltos = [r.relative_to(ventanilla).as_posix() for r in archivos]
            (recibido.sin_lider if campana else recibido.sin_campana).extend(sueltos)
            continue
        dudas = [
            f'"{nombre}" se parece a "{conocido}"'
            for nombre, conocido in parecidos(raiz, campana, nombres[1:])
            if normalizar(nombre) not in confirmados
        ]
        if dudas:
            lugar = carpeta.relative_to(ventanilla).as_posix()
            recibido.por_confirmar += [f"{lugar}: {duda}" for duda in dudas]
            continue
        base = raiz / campana
        destino = base
        for nombre in nombres[1:]:
            destino = _carpeta_de(destino, nombre)
        persona = " / ".join(destino.relative_to(base).parts)
        entrega = _entrega_nueva(destino, dia)
        hay_nuevos = False
        for ruta in archivos:
            huella = hashlib.sha256(ruta.read_bytes()).hexdigest()
            repetido = (campana, persona, huella) in ya_entregados
            otras = sorted({c for c, _, h in ya_entregados if h == huella and c != campana})
            ya_entregados.add((campana, persona, huella))
            guardado = _mover(ruta, entrega / ("repetidos" if repetido else "originales"))
            if repetido:
                recibido.repetidos.append(f"{campana} / {persona}: {ruta.name}")
            if otras:
                aviso = f"{campana} / {persona}: {ruta.name} también está en {', '.join(otras)}"
                recibido.en_otra_campana.append(aviso)
            hay_nuevos |= not repetido
            fila = {
                "fecha": dia,
                "hora": ahora.strftime("%H:%M"),
                "persona": persona,
                "archivo": guardado.name,
                "estado": "repetido" if repetido else "nuevo",
                "carpeta": entrega.relative_to(base).as_posix(),
                "huella": huella,
            }
            _anotar(base / REGISTRO, fila)
        if hay_nuevos:
            preparar(entrega / "originales", entrega / "trabajo", sin_codigo(destino.name).upper())
            recibido.entregas.append(entrega)
        else:
            informar(raiz, entrega)
    recibido.alerta = alertas.revisar(raiz)  # de una vez, sin esperar a que se lea
    return recibido


def cerrar(raiz: Path, entrega: Path) -> list[Registro]:
    """Cruza las lecturas de una entrega y actualiza el acumulado de esa persona."""
    if (entrega / "cedulas.csv").exists():
        raise FileExistsError(f"{entrega.name} ya está cerrada; no se pisa lo que ya se revisó")
    persona = entrega.parent
    cadena = persona.relative_to(carpeta_de_campana(raiz, entrega)).parts
    registros = cruzar(entrega / "trabajo")
    for r in registros:
        _asignar(r, cadena)
    marcar_repetidas(registros, list(_ya_entregado(persona)), entrega.name)
    escribir_resultados(registros, entrega)
    acumular(persona)
    informar(raiz, entrega)
    return registros


def informar(raiz: Path, entrega: Path) -> Path:
    """Escribe el informe que explica cuántos registros presentó, cuántos cuentan y por qué."""
    base = carpeta_de_campana(raiz, entrega)
    persona = " / ".join(entrega.parent.relative_to(base).parts)
    archivos = [f for f in leer_csv(base / REGISTRO) if f["persona"] == persona]
    return escribir_informe(entrega, base.name, persona, archivos)


def _ya_entregado(persona: Path) -> Iterator[Previo]:
    for entrega in entregas_de(persona):
        for nombre in ("cedulas.csv", "mal_escritas.csv", "revision.csv"):
            for fila in leer_csv(entrega / nombre):
                campos = ("cedula", "nombre", "sublider", "archivo", "ubicacion", "mal_escrita")
                datos = {c: fila.get(c, "") for c in campos}
                motivos = [fila["motivo"]] if "motivo" in fila else []
                registro = Registro(**datos, motivos=motivos)
                yield Previo(registro, entrega.name)


def _asignar(registro: Registro, cadena: tuple[str, ...]) -> None:
    """La carpeta manda: Marta / Pedro / Sara, con los niveles que haya.

    Si la hoja trae arriba un nombre que no está en esa cadena, es alguien que trabaja con el
    último.
    """
    cadena = tuple(map(sin_codigo, cadena))
    en_la_hoja = registro.sublider or registro.lider
    registro.lider = cadena[0].upper()
    if any(_misma_persona(en_la_hoja, nombre) for nombre in cadena):
        registro.sublider = cadena[-1].upper() if len(cadena) > 1 else ""
    else:
        registro.sublider = en_la_hoja


def _misma_persona(a: str, b: str) -> bool:
    """Sí, si a un nombre solo le faltan palabras del otro: Marta Gómez y Marta Gómez Díaz."""
    palabras_a, palabras_b = set(normalizar(a).split()), set(normalizar(b).split())
    return palabras_a <= palabras_b or palabras_b <= palabras_a or parecido(a, b) >= 0.9


def acumular(persona: Path) -> int:
    """Todas las cédulas listas de una persona, sin repetir y con la fecha de la primera vez."""
    unicas: dict[str, dict[str, str | int]] = {}
    for entrega in entregas_de(persona):
        repetidas = [
            f
            for f in leer_csv(entrega / "repetidas.csv")
            if f["cedula"] and not revisar_cedula(f["cedula"])
        ]
        for fila in leer_csv(entrega / "cedulas.csv") + repetidas:
            if fila["cedula"] in unicas:
                unicas[fila["cedula"]]["veces"] += 1
            else:
                dia = CARPETA_DE_ENTREGA.fullmatch(entrega.name)[1]
                unicas[fila["cedula"]] = fila | {"primera_entrega": dia, "veces": 1}
    filas = ([str(f[c]) for c in COLUMNAS_ACUMULADO] for f in unicas.values())
    escribir_csv(persona / "acumulado.csv", COLUMNAS_ACUMULADO, filas)
    return len(unicas)


def entregas_de(persona: Path) -> list[Path]:
    """En orden de llegada: "2026-12-24 (10)" va después de "2026-12-24 (2)"."""
    encontradas = [
        (m[1], int(m[2] or 1), r)
        for r in persona.iterdir()
        if r.is_dir() and (m := CARPETA_DE_ENTREGA.fullmatch(r.name))
    ]
    return [r for _, _, r in sorted(encontradas)]


def pendientes(raiz: Path) -> Iterator[Path]:
    """Entregas archivadas que todavía no se han terminado de leer."""
    for trabajo in sorted(raiz.rglob("trabajo/lote.json")):
        entrega = trabajo.parent.parent
        if not (entrega / "cedulas.csv").exists():
            yield entrega


def _ignorar(ruta: Path) -> bool:
    return ruta.name.startswith((".", "~$")) or (
        ruta.name.lower() in ("thumbs.db", "desktop.ini") or ruta.suffix.lower() in A_MEDIAS
    )


def _carpeta_de(padre: Path, nombre: str) -> Path:
    """Si ya existe "Marta Gómez", "marta gomez" es la misma persona."""
    if CARPETA_DE_ENTREGA.fullmatch(nombre) or normalizar(nombre) == normalizar(POR_LEER):
        raise ValueError(f'"{nombre}" no puede ser el nombre de un líder')
    if padre.is_dir():
        for r in padre.iterdir():
            if r.is_dir() and normalizar(r.name) == normalizar(nombre):
                return r
    return padre / nombre


def _entrega_nueva(persona: Path, dia: str) -> Path:
    entrega, n = persona / dia, 1
    while entrega.exists():
        n += 1
        entrega = persona / f"{dia} ({n})"
    return entrega


def _mover(ruta: Path, carpeta: Path) -> Path:
    carpeta.mkdir(parents=True, exist_ok=True)
    return Path(shutil.move(ruta, carpeta / ruta.name))


def _anotar(ruta: Path, fila: dict[str, str]) -> None:
    nuevo = not ruta.exists()
    with ruta.open("a", encoding="utf-8-sig" if nuevo else "utf-8", newline="") as f:
        escritor = csv.DictWriter(f, COLUMNAS_REGISTRO, delimiter=";")
        if nuevo:
            escritor.writeheader()
        escritor.writerow(fila)


def main() -> None:
    parser = argparse.ArgumentParser(prog="extractor.entregas", description=__doc__)
    pasos = parser.add_subparsers(dest="paso", required=True)
    paso = pasos.add_parser("campana", help="crea la carpeta de una campaña")
    paso.add_argument("raiz", type=Path, help="la carpeta Listados")
    paso.add_argument("nombre", help='cargo y candidato: "Edil - Ana Ruiz"')
    paso = pasos.add_parser("recibir", help='archiva lo que haya en "Por leer"')
    paso.add_argument("raiz", type=Path, help="la carpeta Listados")
    paso.add_argument(
        "--fecha", type=date.fromisoformat, help="día en que entregaron, si no fue hoy: 2026-12-24"
    )
    paso.add_argument(
        "--nuevo",
        action="append",
        default=[],
        metavar="NOMBRE",
        help="ya se confirmó que no es quien se le parece; se puede repetir",
    )
    paso = pasos.add_parser("pendientes", help="entregas archivadas y sin terminar de leer")
    paso.add_argument("raiz", type=Path)
    paso = pasos.add_parser("cerrar", help="cruza las lecturas y actualiza el acumulado")
    paso.add_argument("raiz", type=Path)
    paso.add_argument("entrega", type=Path)
    paso = pasos.add_parser("informe", help="vuelve a escribir el informe de una entrega")
    paso.add_argument("raiz", type=Path)
    paso.add_argument("entrega", type=Path)
    args = parser.parse_args()
    try:
        _correr(args)
    except (OSError, ValueError) as error:
        parser.error(str(error))


def _correr(args: argparse.Namespace) -> None:
    raiz = args.raiz.resolve()
    if args.paso == "campana":
        print(f"Campaña lista: {crear_campana(raiz, args.nombre, POR_LEER)}")
        return
    if args.paso == "recibir":
        recibido = recibir(raiz, args.fecha, args.nuevo)
        if recibido.alerta:
            print(recibido.alerta)
        print(f"Entregas nuevas: {len(recibido.entregas)}")
        for texto in recibido.repetidos:
            print(f"Ya lo había entregado, no se lee otra vez: {texto}")
        for texto in recibido.en_otra_campana:
            print(f"El mismo archivo en dos campañas, confirma que no sea un error: {texto}")
        for texto in recibido.por_confirmar:
            print(f'¿Es la misma persona? Sigue en "{POR_LEER}". {texto}')
        for nombre in recibido.sin_campana:
            print(f'Sin una campaña ya creada, sigue en "{POR_LEER}": {nombre}')
        for nombre in recibido.sin_lider:
            print(f'Sin líder, sigue en "{POR_LEER}": {nombre}')
    elif args.paso == "informe":
        print(informar(raiz, args.entrega.resolve()))
        return
    elif args.paso == "cerrar":
        registros = cerrar(raiz, args.entrega.resolve())
        if alerta := alertas.revisar(raiz):
            print(alerta)
        repetidos = [r for r in registros if r.repetido]
        dudosos = sum(r.dudoso for r in registros if not r.repetido)
        nuevas = sum(r.lista for r in registros)
        mal_escritas = len(registros) - nuevas - len(repetidos) - dudosos
        print(
            f"Listas: {nuevas}. Mal escritas en la hoja: {mal_escritas}. "
            f"A revisión: {dudosos}. Repetidas: {len(repetidos)}."
        )
        hojas = {hoja_de(r): sin_renglon(r.ya_estaba) for r in repetidos if r.repetido == HOJA}
        for hoja, original in hojas.items():
            print(f"Hoja repetida, no se suma: {' '.join(hoja).rstrip()}. Ya estaba en {original}")
        print(f"Informe: {args.entrega / 'informe.html'}")
        return
    for entrega in pendientes(raiz):
        lote = json.loads((entrega / "trabajo" / "lote.json").read_text("utf-8"))
        falta = "Por leer con Claude" if lote["hojas"] else "Sin hojas para leer, lista para cerrar"
        print(f"{falta}: {entrega}")


if __name__ == "__main__":
    main()
