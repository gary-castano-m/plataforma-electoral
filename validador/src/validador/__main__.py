"""Valida cédulas de una en una: el programa prepara la consulta y una persona resuelve el captcha.

    python -m validador --ensayo --campana "Campaña de ensayo" --quien "Gary"

Para parar, cierra la ventana del navegador. Lo ya consultado queda guardado, y la próxima vez sigue
con las que faltan.
"""

import argparse
import sys
from collections import Counter
from contextlib import nullcontext

from .ensayo import pagina_de_ensayo
from .pagina import HayQueParar, Pagina, VentanaCerrada, navegador
from .plataforma import API, ErrorDePlataforma, Plataforma
from .respuesta import Respuesta, simple

OFICIAL = "https://eleccionescolombia.registraduria.gov.co/identificacion"
ESPERA = 180


def validar(
    plataforma: Plataforma, campana: str, pagina: Pagina, quien: str, cuantas: int, preguntar=input
) -> Counter:
    """Devuelve cuántos registros quedaron en cada situación."""
    cuenta: Counter = Counter()
    pendientes = plataforma.pendientes(campana, cuantas)
    if not pendientes:
        print("No falta ninguna por consultar.")
    try:
        for i, persona in enumerate(pendientes, 1):
            cedula = persona["cedula"]
            print(f"\n[{i} de {len(pendientes)}] {cedula}  {' / '.join(persona['nombres'])}")
            print("    Resuelve el captcha en el navegador y pulsa Consultar.")
            pagina.preparar(cedula)
            respuesta = _respuesta(pagina, preguntar)
            if respuesta is None:
                print("    Queda pendiente.")
                continue
            registros = plataforma.anotar(campana, cedula, respuesta, quien)
            if any(r["censo"]["faltaLocalidad"] for r in registros):
                sugerida = registros[0]["censo"].get("localidadSugerida")
                registros = _ubicar(
                    plataforma, campana, cedula, respuesta, quien, preguntar, sugerida
                )
            for registro in registros:
                cuenta[registro["situacion"]] += 1
                print(f"    {registro['entregadoPor']}: {registro['advertencia']}")
    except VentanaCerrada:
        print("\nCerraste el navegador: hasta aquí llegamos.")
    except (HayQueParar, ErrorDePlataforma) as problema:
        print(f"\nPARÉ: {problema}.")
        print(
            "Lo consultado hasta aquí ya quedó guardado. No vuelvas a intentar sin mirar qué pasó."
        )
    return cuenta


def _respuesta(pagina: Pagina, preguntar) -> Respuesta | None:
    while (respuesta := pagina.esperar(ESPERA)) is None:
        que = preguntar(
            "    No reconozco ninguna respuesta. Enter: seguir esperando. s: saltar esta. "
        )
        if que.strip().lower() == "s":
            return None
    if respuesta.resultado == "FUERA_DEL_CENSO":
        # Descuenta a una persona del listado de un líder: lo confirma quien lo está viendo.
        print(f'    La página dice: "{respuesta.novedad}"')
        if preguntar("    ¿Quiere decir que no está en el censo? (s/n) ").strip().lower() != "s":
            return None
    return respuesta


def _ubicar(
    plataforma, campana, cedula, respuesta, quien, preguntar, sugerida: str | None
) -> list[dict]:
    """Campaña de edil: la consulta no dice en qué localidad queda el puesto."""
    municipio, puesto = respuesta.datos["municipio"], respuesta.datos["puesto"]
    if sugerida:
        print(f"    Según la lista de puestos: {sugerida}. Escribe s si es esa.")
    localidad = preguntar(f"    ¿En qué localidad queda {puesto}? (Enter: decirlo después) ")
    if sugerida and localidad.strip().lower() == "s":
        localidad = sugerida
    if localidad.strip():
        plataforma.ubicar_puesto(campana, municipio, puesto, localidad)
    return plataforma.anotar(campana, cedula, respuesta, quien)


def main() -> int:
    opciones = argparse.ArgumentParser(
        prog="validador", description=__doc__, formatter_class=argparse.RawDescriptionHelpFormatter
    )
    donde = opciones.add_mutually_exclusive_group(required=True)
    donde.add_argument("--ensayo", action="store_true", help="una página inventada, para practicar")
    donde.add_argument("--oficial", action="store_true", help="la página de la Registraduría")
    opciones.add_argument("--campana", required=True)
    opciones.add_argument("--quien", required=True, help="quién va a resolver los captchas")
    opciones.add_argument("--cuantas", type=int, default=20, help="de 1 a 200 (por defecto, 20)")
    opciones.add_argument("--plataforma", default=API)
    pedido = opciones.parse_args()

    try:
        plataforma = Plataforma(pedido.plataforma)
        campana = plataforma.campana(pedido.campana)
        # Ni respuestas inventadas en una campaña real, ni cédulas inventadas en la página oficial.
        es_de_ensayo = "ensayo" in simple(campana["nombre"]).split()
        if pedido.ensayo and not es_de_ensayo:
            raise ErrorDePlataforma(
                'para ensayar, usa una campaña que tenga la palabra "ensayo" en el nombre'
            )
        if pedido.oficial and es_de_ensayo:
            raise ErrorDePlataforma("una campaña de ensayo no se consulta en la página oficial")
        direccion = pagina_de_ensayo() if pedido.ensayo else nullcontext(OFICIAL)
        with direccion as url, navegador() as ventana:
            cuenta = validar(
                plataforma, campana["id"], Pagina(ventana, url), pedido.quien, pedido.cuantas
            )
    except (HayQueParar, ErrorDePlataforma) as problema:
        print(f"No se pudo empezar: {problema}.", file=sys.stderr)
        return 1
    if cuenta:
        resumen = ", ".join(f"{n} {s.lower().replace('_', ' ')}" for s, n in cuenta.most_common())
        print(f"\nRegistros de hoy: {resumen}.")
    return 0


if __name__ == "__main__":
    sys.exit(main())
