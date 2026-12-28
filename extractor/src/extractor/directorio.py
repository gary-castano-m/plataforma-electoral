"""Quiénes ya han entregado, para no volver líder nuevo a alguien que ya estaba.

Puede recibir el listado otra persona, un mes después, y escribir el nombre de otra forma. Antes de
abrir una carpeta nueva se busca a quién se parece. Si hay alguien, se pregunta: no se unen solos.
"""

import re
from dataclasses import dataclass
from pathlib import Path

from .campanas import campanas
from .proceso import leer_csv
from .reglas import normalizar, parecido

# Más bajo que para decidir solo: aquí preguntar de más cuesta menos que duplicar a alguien.
SE_PARECE = 0.8
LEIDOS = ("cedulas.csv", "repetidas.csv", "mal_escritas.csv", "revision.csv")
CODIGO = re.compile(r"[\s(]+L-(\d{4,})\)?\s*$", re.IGNORECASE)


def nombre_y_codigo(carpeta: str) -> tuple[str, str]:
    """De "Marta Gómez L-0042" a ("Marta Gómez", "L-0042"). El código lo da la plataforma."""
    m = CODIGO.search(carpeta)
    return (carpeta[: m.start()], f"L-{m[1]}") if m else (carpeta, "")


def sin_codigo(carpeta: str) -> str:
    return nombre_y_codigo(carpeta)[0]


@dataclass(frozen=True)
class Conocido:
    """Un líder o sublíder, con los que tiene arriba: ("Marta Gómez", "Pedro Ruiz")."""

    campana: str
    cadena: tuple[str, ...]

    @property
    def clave(self) -> tuple[str, ...]:
        return clave_de(self.campana, self.cadena)

    def __str__(self) -> str:
        return " / ".join((self.campana, *self.cadena))


def clave_de(campana: str, cadena: tuple[str, ...]) -> tuple[str, ...]:
    return campana, *map(normalizar, cadena)


def conocidos(raiz: Path) -> dict[tuple[str, ...], Conocido]:
    """Los que tienen carpeta y los sublíderes que solo aparecen escritos en las hojas."""
    encontrados = {}

    def agregar(campana: str, cadena: tuple[str, ...]) -> None:
        conocido = Conocido(campana, cadena)
        encontrados.setdefault(conocido.clave, conocido)

    for campana in campanas(raiz):
        base = raiz / campana
        for carpeta in sorted({f["carpeta"] for f in leer_csv(base / "entregas.csv")}):
            cadena = Path(carpeta).parts[:-1]
            for i in range(len(cadena)):
                agregar(campana, cadena[: i + 1])
            en_la_carpeta = {normalizar(sin_codigo(n)) for n in cadena}
            for nombre in LEIDOS:
                for fila in leer_csv(base / carpeta / nombre):
                    if fila["sublider"] and normalizar(fila["sublider"]) not in en_la_carpeta:
                        agregar(campana, (*cadena, fila["sublider"]))
    return encontrados


def parecidos(raiz: Path, campana: str, cadena: tuple[str, ...]) -> list[tuple[str, Conocido]]:
    """Por cada nombre nuevo de la cadena, los conocidos que podrían ser la misma persona.

    El mismo nombre en otra campaña no se pregunta: puede entregar en las dos. Escrito distinto, sí.
    """
    todos = conocidos(raiz)
    dudas = []
    for i, nombre in enumerate(cadena):
        if clave_de(campana, cadena[: i + 1]) in todos:
            continue
        arriba = {clave_de(campana, cadena[: n + 1]) for n in range(i)}
        for conocido in todos.values():
            uno, su_codigo = nombre_y_codigo(conocido.cadena[-1])
            otro, codigo = nombre_y_codigo(nombre)
            igual = normalizar(uno) == normalizar(otro)
            if conocido.clave in arriba or (igual and conocido.campana != campana):
                continue
            if su_codigo and codigo:  # con los dos códigos no hay que mirar el nombre
                es_duda = su_codigo == codigo
            else:
                es_duda = igual or _se_parecen(uno, otro)
            if es_duda:
                dudas.append((nombre, conocido))
    return dudas


def _se_parecen(a: str, b: str) -> bool:
    """Marta Gomes, Gómez Marta y Marta Gómez Díaz se parecen a Marta Gómez."""
    palabras_a, palabras_b = set(normalizar(a).split()), set(normalizar(b).split())
    return palabras_a <= palabras_b or palabras_b <= palabras_a or parecido(a, b) >= SE_PARECE
