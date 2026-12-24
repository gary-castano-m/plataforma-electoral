"""Módulo 1: el lote de un líder, leído por Claude.

    python -m extractor.lote preparar entrada/Marta trabajo/marta
    (Claude hace las lecturas: ver .claude/skills/leer-listados/SKILL.md)
    python -m extractor.lote cruzar trabajo/marta salida

`preparar` separa lo que ya es texto (Word, Excel, PDF digital), que se extrae sin adivinar, de
las hojas que son imagen. De cada hoja saca dos juegos de recortes distintos, uno por lectura.

`cruzar` compara las lecturas y aplica las reglas de siempre. Una cédula sale lista solo si dos
lecturas la escribieron igual y ninguna dejó dudas.
"""

import argparse
import csv
import json
from collections import defaultdict
from dataclasses import dataclass
from pathlib import Path

from PIL import Image

from .lectores import ArchivoNoSoportado, leer_archivo
from .modelos import Fila, Registro
from .ocr import LectorImagen
from .proceso import guardar, listar_archivos
from .reglas import Interprete, parecido, revisar_cedula, revisar_nombre

COLUMNAS_LECTURA = ["hoja", "renglon", "nombre", "cedula", "nota", "duda"]
# Cada lectura ve la hoja partida distinto: así un corte malo no engaña a las dos por igual.
FRANJAS = {"lectura1": 2, "lectura2": 3}
TRASLAPE = 0.04
LADO_MAXIMO = 2000


@dataclass
class Leido:
    nombre: str
    cedula: str
    nota: str = ""
    duda: str = ""

    @property
    def segura(self) -> bool:
        return bool(self.cedula) and "?" not in self.cedula and not self.duda


class Apartador(LectorImagen):
    """No lee las imágenes: las guarda en recortes para que las lea Claude."""

    def __init__(self, trabajo: Path):
        self.trabajo = trabajo
        self.archivo = ""
        self.hojas: list[dict] = []

    def leer_filas(self, imagen: Image.Image, lugar: str) -> list[Fila]:
        numero = len(self.hojas) + 1
        self.hojas.append({"hoja": numero, "archivo": self.archivo, "lugar": lugar})
        ancho, alto = imagen.size
        for lectura, franjas in FRANJAS.items():
            carpeta = self.trabajo / lectura
            carpeta.mkdir(parents=True, exist_ok=True)
            for n in range(franjas):
                arriba = max(0, int((n / franjas - TRASLAPE) * alto))
                abajo = min(alto, int(((n + 1) / franjas + TRASLAPE) * alto))
                recorte = imagen.crop((0, arriba, ancho, abajo))
                recorte.thumbnail((LADO_MAXIMO, LADO_MAXIMO))
                recorte.save(carpeta / f"h{numero:03d}_{n + 1}.jpg", quality=90)
        return []


def preparar(entrada: Path, trabajo: Path, lider: str = "") -> tuple[int, int]:
    """Devuelve (hojas para leer, registros que salieron del texto digital)."""
    if trabajo.exists() and any(trabajo.iterdir()):
        raise FileExistsError(f"{trabajo} ya tiene un lote; usa otra carpeta")
    trabajo.mkdir(parents=True, exist_ok=True)
    lider = lider or entrada.resolve().name.upper()  # si la hoja no dice el líder, es la carpeta
    apartador = Apartador(trabajo)
    digitales: list[Registro] = []
    for ruta in listar_archivos(entrada):
        archivo = apartador.archivo = ruta.relative_to(entrada).as_posix()
        antes = len(apartador.hojas)
        try:
            registros = Interprete(archivo, lider).interpretar(leer_archivo(ruta, apartador))
        except ArchivoNoSoportado as error:
            registros = [Registro(archivo=archivo, motivos=[str(error)])]
        except Exception as error:  # un archivo dañado no puede tumbar el lote
            motivo = f"no se pudo leer el archivo: {type(error).__name__}"
            registros = [Registro(archivo=archivo, motivos=[motivo])]
        if not registros and len(apartador.hojas) == antes:
            motivo = "no se encontró ninguna cédula en el archivo"
            registros = [Registro(archivo=archivo, motivos=[motivo])]
        digitales += registros
    datos = {
        "lider": lider,
        "hojas": apartador.hojas,
        "digitales": [vars(r) for r in digitales],
    }
    (trabajo / "lote.json").write_text(json.dumps(datos, ensure_ascii=False), encoding="utf-8")
    return len(apartador.hojas), len(digitales)


def leer_lectura(ruta: Path) -> dict[tuple[int, int], Leido]:
    with ruta.open(encoding="utf-8-sig", newline="") as f:
        lector = csv.DictReader(f, delimiter=";")
        if lector.fieldnames != COLUMNAS_LECTURA:
            raise ValueError(f"{ruta.name}: las columnas deben ser {';'.join(COLUMNAS_LECTURA)}")
        lectura: dict[tuple[int, int], Leido] = {}
        for fila in lector:
            clave = int(fila["hoja"]), int(fila["renglon"])
            if clave in lectura:
                raise ValueError(f"{ruta.name}: hoja {clave[0]}, renglón {clave[1]} está dos veces")
            valores = {c: (fila[c] or "").strip() for c in COLUMNAS_LECTURA[2:]}
            valores["cedula"] = "".join(c for c in valores["cedula"] if c not in " .,-")
            lectura[clave] = Leido(**valores)
    return lectura


def decidir(lecturas: list[Leido | None]) -> tuple[Leido, list[str], str]:
    """De dos o tres lecturas del mismo renglón: qué se queda, por qué dudar y si está mal escrita.

    Son dos problemas distintos. Una duda es nuestra y se aclara mirando la hoja. Una cédula mal
    escrita se leyó bien, y no se corrige ni se adivina: va así a la validación.
    """
    vistas = [x for x in lecturas if x]
    # La última es la que miró con más cuidado: la tercera solo se hace donde hubo dudas. Aun así
    # no decide sola, otra lectura segura tiene que haber escrito el mismo número.
    elegido = vistas[-1]
    imposible = (revisar_cedula(elegido.cedula) or "") if elegido.cedula.isdigit() else ""
    motivos: list[str] = []
    if not (elegido.segura and any(x.segura and x.cedula == elegido.cedula for x in vistas[:-1])):
        motivos = [f"no es seguro: {d}" for d in dict.fromkeys(x.duda for x in vistas) if d]
        if len({x.cedula for x in vistas}) > 1:
            motivos.append("las lecturas no coinciden")
        elif len(vistas) == 1:
            motivos.append("solo una lectura encontró este renglón")
        elif "?" in elegido.cedula and not motivos:
            motivos.append("un dígito no se distingue")
        elif not elegido.cedula:
            motivos.append("no tiene cédula")
        elif not motivos:
            motivos.append("no hay dos lecturas seguras")
    if elegido.cedula and "?" not in elegido.cedula and not elegido.cedula.isdigit():
        motivos.append("la cédula tiene algo que no es un dígito")
    elif imposible and len({x.cedula for x in vistas}) > 1:
        # Para decir que la escribieron mal, ninguna lectura puede haber visto otra cosa.
        motivos.append("las lecturas no coinciden")
    mal_escrita = imposible if not motivos else ""
    if imposible and motivos:
        motivos.append(imposible)
    # El nombre pesa menos que la cédula: basta que dos lecturas lo escriban casi igual.
    nombre = vistas[0].nombre
    if motivo := revisar_nombre(nombre):
        motivos.append(motivo)
    elif all(parecido(nombre, x.nombre) < 0.9 for x in vistas[1:]):
        motivos.append("el nombre se leyó distinto")
    return Leido(nombre, elegido.cedula), motivos, mal_escrita


def cruzar(trabajo: Path) -> list[Registro]:
    datos = json.loads((trabajo / "lote.json").read_text(encoding="utf-8"))
    registros = [Registro(**r) for r in datos["digitales"]]
    for r in registros:
        # En un Word o un Excel no hay letra que descifrar: un largo imposible lo escribieron así.
        if r.motivos and r.motivos == [revisar_cedula(r.cedula)]:
            r.mal_escrita, r.motivos = r.motivos[0], []
    if not datos["hojas"]:
        return registros
    lecturas = [leer_lectura(trabajo / f"{nombre}.csv") for nombre in FRANJAS]
    if (trabajo / "lectura3.csv").exists():
        lecturas.append(leer_lectura(trabajo / "lectura3.csv"))
    hojas = {h["hoja"]: h for h in datos["hojas"]}
    if ajenas := {hoja for x in lecturas for hoja, _ in x} - set(hojas):
        raise ValueError(f"las lecturas hablan de una hoja que no existe: {min(ajenas)}")

    de_imagen: list[Registro] = []
    for numero, hoja in hojas.items():
        renglones = sorted({r for x in lecturas for h, r in x if h == numero and r > 0})
        encabezado = next((x[numero, 0] for x in lecturas if (numero, 0) in x), None)
        lider = (encabezado.nombre.upper() if encabezado else "") or datos["lider"]
        lugar = hoja["lugar"] or "foto"
        if not renglones:
            motivo = "ninguna lectura encontró personas en esta hoja"
            de_imagen.append(
                Registro(archivo=hoja["archivo"], ubicacion=lugar, lider=lider, motivos=[motivo])
            )
        for renglon in renglones:
            versiones = [x.get((numero, renglon)) for x in lecturas]
            elegido, motivos, mal_escrita = decidir(versiones)
            de_imagen.append(
                Registro(
                    cedula=elegido.cedula,
                    nombre=elegido.nombre.upper(),
                    lider=lider,
                    archivo=hoja["archivo"],
                    ubicacion=f"{lugar}, renglón {renglon}",
                    texto_original=" | ".join(
                        f"lectura {n}: {x.cedula} {x.nombre}" + (f" ({x.nota})" if x.nota else "")
                        for n, x in enumerate(versiones, 1)
                        if x
                    ),
                    motivos=motivos,
                    mal_escrita=mal_escrita,
                )
            )
    _marcar_cedulas_con_dos_nombres(de_imagen)
    return registros + de_imagen


def _marcar_cedulas_con_dos_nombres(registros: list[Registro]) -> None:
    """Una cédula con dos nombres distintos: en alguno de los dos renglones hay un error."""
    por_cedula = defaultdict(list)
    for r in registros:
        if r.cedula and "?" not in r.cedula:
            por_cedula[r.cedula].append(r)
    for iguales in por_cedula.values():
        for r in iguales:
            for otro in iguales:
                if parecido(r.nombre, otro.nombre) < 0.7:
                    lugar = f"{otro.archivo}, {otro.ubicacion}"
                    r.motivos.append(f"la misma cédula está con otro nombre en {lugar}")


def por_desempatar(trabajo: Path) -> list[str]:
    """Los renglones que una tercera lectura debe mirar, sin decir qué leyeron las otras.

    También van los números imposibles: antes de decir que alguien escribió mal su cédula, se
    descarta que el error sea nuestro.
    """
    primera, segunda = (leer_lectura(trabajo / f"{nombre}.csv") for nombre in FRANJAS)
    dudosos = defaultdict(list)
    for hoja, renglon in sorted(set(primera) | set(segunda)):
        a, b = primera.get((hoja, renglon)), segunda.get((hoja, renglon))
        iguales = a and b and a.segura and b.segura and a.cedula == b.cedula
        if renglon and (not iguales or revisar_cedula(a.cedula)):
            dudosos[hoja].append(str(renglon))
    return [f"hoja {h}: renglones {', '.join(r)}" for h, r in dudosos.items()]


def main() -> None:
    parser = argparse.ArgumentParser(prog="extractor.lote", description=__doc__)
    pasos = parser.add_subparsers(dest="paso", required=True)
    paso = pasos.add_parser("preparar", help="separa las hojas que hay que leer")
    paso.add_argument("entrada", type=Path, help="carpeta de un líder, con su nombre")
    paso.add_argument("trabajo", type=Path, help="carpeta nueva para este lote")
    paso = pasos.add_parser("dudas", help="lista los renglones para la tercera lectura")
    paso.add_argument("trabajo", type=Path)
    paso = pasos.add_parser("cruzar", help="compara las lecturas y crea los CSV")
    paso.add_argument("trabajo", type=Path)
    paso.add_argument("salida", type=Path)
    args = parser.parse_args()
    try:
        _correr(args)
    except (FileExistsError, FileNotFoundError, NotADirectoryError, ValueError) as error:
        parser.error(str(error))


def _correr(args: argparse.Namespace) -> None:
    if args.paso == "preparar":
        if not args.entrada.is_dir():
            raise NotADirectoryError(f"no existe la carpeta {args.entrada}")
        hojas, digitales = preparar(args.entrada, args.trabajo)
        print(f"Hojas para leer: {hojas}. Registros ya extraídos de texto digital: {digitales}.")
    elif args.paso == "dudas":
        print("\n".join(por_desempatar(args.trabajo)) or "No hay dudas.")
    else:
        registros = cruzar(args.trabajo)
        destino = guardar(registros, args.salida)
        dudosos = sum(r.dudoso for r in registros)
        print(f"Listas: {len(registros) - dudosos}. A revisión: {dudosos}. En {destino}")


if __name__ == "__main__":
    main()
