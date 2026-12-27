"""Entiende lo que muestra la página. No abre nada: recibe texto y devuelve datos.

No busca cajas con un nombre interno (que cambian cuando rediseñan la página), sino los títulos que
ve una persona: DEPARTAMENTO, MUNICIPIO, PUESTO, DIRECCIÓN, MESA.
"""

import re
import unicodedata
from dataclasses import dataclass, field

TITULOS = {
    "departamento": "departamento",
    "municipio": "municipio",
    "puesto": "puesto",
    "puesto de votacion": "puesto",
    "nombre del puesto": "puesto",
    "lugar de votacion": "puesto",
    "direccion": "direccion",
    "direccion puesto": "direccion",
    "direccion del puesto": "direccion",
    "mesa": "mesa",
    "numero de mesa": "mesa",
    "nuip": "cedula",
    "cedula": "cedula",
    "numero de cedula": "cedula",
    "documento": "cedula",
    "numero de documento": "cedula",
}
INDISPENSABLES = {"departamento", "municipio", "puesto"}
NO_ESTA = re.compile(
    r"\bno (se )?(encuentra|encontro|encontraron|aparece|figura|registra|esta|existe|existen|hay)\b"
    r"|\b(cancelada|baja|suspendid[oa]s?|inhabilitad[oa]s?)\b"
)
BLOQUEO = re.compile(
    r"access denied|acceso denegado|forbidden|request (blocked|unsuccessful)|unusual traffic"
    r"|demasiadas (consultas|solicitudes)|too many requests|limite de consultas"
)


@dataclass(frozen=True)
class Contenido:
    """Lo que hay a la vista en la página."""

    filas: tuple[tuple[str, ...], ...] = ()
    lineas: tuple[str, ...] = ()


@dataclass(frozen=True)
class Respuesta:
    resultado: str
    datos: dict[str, str] = field(default_factory=dict)
    novedad: str | None = None


def simple(texto: str) -> str:
    """Sin tildes, mayúsculas ni puntuación, para comparar."""
    sin_tildes = "".join(
        c for c in unicodedata.normalize("NFD", texto) if not unicodedata.combining(c)
    )
    return " ".join(re.sub(r"[^a-z0-9]+", " ", sin_tildes.lower()).split())


def digitos(texto: str) -> str:
    return re.sub(r"\D", "", texto)


def entender(antes: Contenido, ahora: Contenido) -> Respuesta | None:
    """La respuesta, o None si la página todavía no ha contestado.

    Solo mira lo que apareció después de preparar la consulta: un aviso fijo como "si no aparece en
    el censo, acérquese a..." no es la respuesta sobre esta persona.
    """
    datos = _puesto(ahora)
    if datos and datos != _puesto(antes):
        return Respuesta("EN_CENSO", datos)
    ya_estaban = set(antes.lineas)
    for linea in ahora.lineas:
        if linea not in ya_estaban and NO_ESTA.search(simple(linea)):
            return Respuesta("FUERA_DEL_CENSO", novedad=linea[:500])
    return None


def bloqueada(contenido: Contenido) -> bool:
    return any(BLOQUEO.search(simple(linea)) for linea in contenido.lineas)


def _puesto(contenido: Contenido) -> dict[str, str] | None:
    datos: dict[str, str] = {}
    for i, fila in enumerate(contenido.filas):
        titulos = [TITULOS.get(simple(celda)) for celda in fila]
        if sum(t is not None for t in titulos) >= 3 and i + 1 < len(contenido.filas):
            # Los títulos van arriba y los datos en la fila siguiente.
            for titulo, valor in zip(titulos, contenido.filas[i + 1], strict=False):
                _anotar(datos, titulo, valor)
        elif len(fila) == 2:
            _anotar(datos, titulos[0], fila[1])
    for linea in contenido.lineas:
        titulo, dos_puntos, valor = linea.partition(":")
        if dos_puntos:
            _anotar(datos, TITULOS.get(simple(titulo)), valor)
    return datos if INDISPENSABLES <= datos.keys() else None


def _anotar(datos: dict[str, str], titulo: str | None, valor: str) -> None:
    valor = " ".join(valor.split())
    # Si el "valor" es otro título, eran dos títulos seguidos y no un dato.
    if titulo and valor and simple(valor) not in TITULOS:
        datos.setdefault(titulo, valor)
