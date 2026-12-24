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
COLUMNAS_MAL_ESCRITAS = ["mal_escrita", *COLUMNAS]
COLUMNAS_REPETIDAS = ["repetido", "ya_estaba", *COLUMNAS]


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
    escribir_resultados(registros, destino)
    return destino


def escribir_resultados(registros: list[Registro], destino: Path) -> None:
    repetidos = [r for r in registros if r.repetido]
    listos = [r for r in registros if r.lista]
    dudosos = [r for r in registros if r.dudoso and not r.repetido]
    escribir_csv(destino / "cedulas.csv", COLUMNAS, _filas(listos, COLUMNAS))
    escribir_csv(destino / "revision.csv", COLUMNAS_REVISION, _filas(dudosos, COLUMNAS_REVISION))
    # Una cédula mal escrita no es una duda: se leyó bien y así va a la validación.
    mal_escritas = [r for r in registros if r.mal_escrita and not r.dudoso and not r.repetido]
    if mal_escritas:
        filas = _filas(mal_escritas, COLUMNAS_MAL_ESCRITAS)
        escribir_csv(destino / "mal_escritas.csv", COLUMNAS_MAL_ESCRITAS, filas)
    if repetidos:
        filas = _filas(repetidos, COLUMNAS_REPETIDAS)
        escribir_csv(destino / "repetidas.csv", COLUMNAS_REPETIDAS, filas)


def _filas(registros: list[Registro], columnas: list[str]) -> Iterable[list[str]]:
    for r in registros:
        datos = vars(r) | {"motivo": "; ".join(r.motivos), "confianza": f"{r.confianza:.2f}"}
        yield [datos[c] for c in columnas]


def escribir_csv(ruta: Path, columnas: list[str], filas: Iterable[list[str]]) -> None:
    # utf-8-sig y punto y coma: así Excel en español lo abre bien, con tildes y columnas.
    with ruta.open("w", encoding="utf-8-sig", newline="") as f:
        escritor = csv.writer(f, delimiter=";")
        escritor.writerow(columnas)
        for fila in filas:
            escritor.writerow([_sin_formulas(valor) for valor in fila])


def leer_csv(ruta: Path) -> list[dict[str, str]]:
    if not ruta.exists():
        return []
    with ruta.open(encoding="utf-8-sig", newline="") as f:
        return list(csv.DictReader(f, delimiter=";"))


def _sin_formulas(valor: str) -> str:
    """Excel ejecuta lo que empiece por =, +, - o @. El apóstrofo lo deja como simple texto."""
    return f"'{valor}" if valor.startswith(("=", "+", "-", "@")) else valor
