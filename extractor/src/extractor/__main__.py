"""La línea de comandos: python -m extractor entrada salida"""

import argparse
from collections import Counter
from pathlib import Path

from .ocr import OcrLocal
from .proceso import guardar, listar_archivos, procesar_archivo


def main() -> None:
    parser = argparse.ArgumentParser(
        prog="extractor", description="Convierte una carpeta de listados en un CSV de cédulas."
    )
    parser.add_argument("entrada", type=Path, help="carpeta con los archivos de los líderes")
    parser.add_argument("salida", type=Path, help="carpeta donde quedan los CSV")
    parser.add_argument(
        "--confiar-ocr",
        action="store_true",
        help="deja pasar lo leído de imágenes si el OCR está muy seguro; solo para listados "
        "impresos a máquina, nunca para letra a mano",
    )
    args = parser.parse_args()
    if not args.entrada.is_dir():
        parser.error(f"no existe la carpeta {args.entrada}")

    motor = OcrLocal()
    registros = []
    for ruta in listar_archivos(args.entrada):
        nuevos = procesar_archivo(ruta, args.entrada, motor, args.confiar_ocr)
        dudosos = sum(r.dudoso for r in nuevos)
        nombre = ruta.relative_to(args.entrada)
        print(f"{nombre}: {len(nuevos) - dudosos} listos, {dudosos} a revisión")
        registros += nuevos
    if not registros:
        parser.error(f"la carpeta {args.entrada} está vacía")

    destino = guardar(registros, args.salida)
    listos = [r for r in registros if not r.dudoso]
    print(f"\nListos para validar: {len(listos)}")
    print(f"Para revisar a mano: {len(registros) - len(listos)}")
    repetidas = sum(n > 1 for n in Counter(r.cedula for r in listos).values())
    if repetidas:
        print(f"Cédulas que aparecen más de una vez: {repetidas} (se resuelven en la etapa 3)")
    print("Por líder:")
    for lider, n in Counter(r.lider or "(sin líder)" for r in listos).most_common():
        print(f"  {lider}: {n}")
    print(f"\nResultado en {destino}")


if __name__ == "__main__":
    main()
