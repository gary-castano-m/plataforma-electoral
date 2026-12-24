"""Reconoce lo que una persona ya había entregado, aunque llegue en otra foto.

Dos fotos de la misma hoja son archivos distintos, así que no sirve comparar archivos: se compara
a quiénes trae cada hoja. Nada se borra: lo repetido queda aparte y dice dónde estaba antes.
"""

import re
from collections import defaultdict
from dataclasses import dataclass

from .modelos import Registro
from .reglas import normalizar, parecido

HOJA = "hoja repetida"
REGISTRO = "registro repetido"
DE_OTRO_SUBLIDER = "ya lo entregó otro sublíder"

# Una hoja es la misma si casi todas sus cédulas estaban juntas en otra. No se exigen todas:
# alguna puede leerse distinto, o pudieron escribir más personas en los renglones libres.
MINIMO_IGUALES = 3
PARTE_IGUAL = 0.8


@dataclass
class Previo:
    """Un registro que ya estaba, en esta entrega o en otra."""

    registro: Registro
    entrega: str

    @property
    def hoja(self) -> tuple[str, str, str]:
        return self.entrega, *hoja_de(self.registro)

    @property
    def lugar(self) -> str:
        return f"{self.entrega}, {self.registro.archivo}, {self.registro.ubicacion}"


def hoja_de(registro: Registro) -> tuple[str, str]:
    """("listas.pdf", "página 2") para todo lo que está en "página 2, renglón 5"."""
    return registro.archivo, sin_renglon(registro.ubicacion)


def sin_renglon(lugar: str) -> str:
    return re.sub(r"(, )?(renglón|fila|línea|párrafo|persona) \d+$", "", lugar)


def marcar_repetidas(registros: list[Registro], previos: list[Previo], entrega: str) -> None:
    """Llena `repetido` y `ya_estaba` en los registros que esa persona ya había entregado."""
    previos = list(previos)
    hojas = defaultdict(list)
    for r in registros:
        hojas[hoja_de(r)].append(r)
    for renglones in hojas.values():
        original = _hoja_original(renglones, previos)
        de_antes = [p for p in previos if p.hoja == original]
        for r in renglones:
            if de_antes:
                _comparar_con_la_hoja(r, de_antes)
            if not r.repetido:
                _comparar_con_todo(r, previos)
            if not r.repetido:
                previos.append(Previo(r, entrega))


def _hoja_original(renglones: list[Registro], previos: list[Previo]) -> tuple | None:
    cedulas = {r.cedula for r in renglones if r.cedula.isdigit()}
    iguales = defaultdict(set)
    for p in previos:
        if p.registro.cedula in cedulas:
            iguales[p.hoja].add(p.registro.cedula)
    if not iguales:
        return None
    hoja = max(iguales, key=lambda h: len(iguales[h]))
    suficientes = max(MINIMO_IGUALES, PARTE_IGUAL * len(cedulas))
    return hoja if len(iguales[hoja]) >= suficientes else None


def _comparar_con_la_hoja(r: Registro, de_antes: list[Previo]) -> None:
    """En una hoja repetida basta el nombre para saber cuál renglón es."""
    p = next((p for p in de_antes if r.cedula.isdigit() and p.registro.cedula == r.cedula), None)
    p = p or max(de_antes, key=lambda p: parecido(r.nombre, p.registro.nombre))
    if parecido(r.nombre, p.registro.nombre) < 0.9:
        return
    seguro_antes = not p.registro.dudoso
    if seguro_antes and not r.dudoso and p.registro.cedula != r.cedula:
        r.motivos.append(f"en la misma hoja, entregada antes, se leyó otro número: {p.lugar}")
    elif seguro_antes or r.dudoso:
        # Si antes se leyó bien vale ese número. Si las dos veces hubo dudas, se revisa una sola.
        r.cedula = p.registro.cedula if seguro_antes else ""
        r.repetido, r.ya_estaba = HOJA, p.lugar


def _comparar_con_todo(r: Registro, previos: list[Previo]) -> None:
    for p in previos:
        if p.registro.dudoso or not r.cedula or p.registro.cedula != r.cedula:
            continue
        if parecido(r.nombre, p.registro.nombre) >= 0.7:
            otro = normalizar(r.sublider) != normalizar(p.registro.sublider)
            r.repetido, r.ya_estaba = DE_OTRO_SUBLIDER if otro else REGISTRO, p.lugar
        else:
            r.motivos.append(f"la misma cédula está con otro nombre en {p.lugar}")
        return
