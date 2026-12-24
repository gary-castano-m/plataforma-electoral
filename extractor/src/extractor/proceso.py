"""El flujo completo: carpeta -> lectores -> reglas -> dos CSV."""

import csv
from collections.abc import Iterable
from datetime import datetime
from pathlib import Path

from .lectores import ArchivoNoSoportado, leer_archivo
from .modelos import Registro
from .ocr import LectorImagen
from .reglas import Interprete

COLUMNAS = ["cedula", "nombre", "lider", "sublider", "puesto", "archivo", "ubicacion", "confianza"]
COLUMNAS_REVISION = ["motivo", *COLUMNAS, "texto_original"]


def listar_archivos(carpeta: Path) -> list[Path]:
    """Todos los archivos, menos los ocultos y los temporales que Word crea (~$listado.docx)."""
    return sorted(
        r for r in carpeta.rglob("*") if r.is_file() and not r.name.startswith((".", "~$"))
    )


def procesar_archivo(
    ruta: Path, carpeta: Path, motor: LectorImagen, confiar_ocr: bool = False
) -> list[Registro]:
    relativa = ruta.relative_to(carpeta)
    # entrada/Marta Gómez/lista.pdf -> si el documento no dice el líder, es la carpeta.
    lider = relativa.parts[0].upper() if len(relativa.parts) > 1 else ""
    archivo = relativa.as_posix()
    try:
        registros = Interprete(archivo, lider, confiar_ocr).interpretar(leer_archivo(ruta, motor))
    except ArchivoNoSoportado as error:
        motivo = str(error)
    except Exception as error:  # un archivo dañado no puede tumbar a los otros cien
        motivo = f"no se pudo leer el archivo: {type(error).__name__}: {error}"
    else:
        if registros:
            return registros
        motivo = "no se encontró ninguna cédula en el archivo"
    return [Registro(lider=lider, archivo=archivo, confianza=0.0, motivos=[motivo])]


def guardar(registros: list[Registro], salida: Path) -> Path:
    """Cada corrida va en su propia carpeta: así nunca se pisa una revisión ya empezada."""
    destino = salida / datetime.now().strftime("%Y-%m-%d_%H%M%S")
    destino.mkdir(parents=True)
    _escribir(destino / "cedulas.csv", COLUMNAS, (r for r in registros if not r.dudoso))
    _escribir(destino / "revision.csv", COLUMNAS_REVISION, (r for r in registros if r.dudoso))
    return destino


def _escribir(ruta: Path, columnas: list[str], registros: Iterable[Registro]) -> None:
    # utf-8-sig y punto y coma: así Excel en español lo abre bien, con tildes y columnas.
    with ruta.open("w", encoding="utf-8-sig", newline="") as f:
        escritor = csv.writer(f, delimiter=";")
        escritor.writerow(columnas)
        for r in registros:
            datos = vars(r) | {"motivo": "; ".join(r.motivos), "confianza": f"{r.confianza:.2f}"}
            escritor.writerow([_sin_formulas(datos[c]) for c in columnas])


def _sin_formulas(valor: str) -> str:
    """Excel ejecuta lo que empiece por =, +, - o @. El apóstrofo lo deja como simple texto."""
    return f"'{valor}" if valor.startswith(("=", "+", "-", "@")) else valor
