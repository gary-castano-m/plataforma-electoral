"""El router y los lectores: cada tipo de archivo entra distinto, pero todos devuelven filas."""

import csv
import io
from pathlib import Path

from PIL import Image

from .modelos import Celda, Fila
from .ocr import LectorImagen, leer_imagen


class ArchivoNoSoportado(Exception):
    pass


def leer_archivo(ruta: Path, motor: LectorImagen) -> list[Fila]:
    """El router: mira la extensión y llama al lector que toca."""
    lector = LECTORES.get(ruta.suffix.lower())
    if lector is None:
        raise ArchivoNoSoportado(
            f"formato {ruta.suffix or 'sin extensión'} no soportado; "
            "guárdalo como .docx, .xlsx, .pdf o .jpg"
        )
    return lector(ruta, motor)


def _leer_word(ruta: Path, motor: LectorImagen) -> list[Fila]:
    from docx import Document
    from docx.table import Table

    documento = Document(str(ruta))
    filas = [
        Fila([Celda(p.text)], "encabezado de página")
        for seccion in documento.sections
        for p in seccion.header.paragraphs
    ]
    parrafo = tabla = 0
    for bloque in documento.iter_inner_content():
        if isinstance(bloque, Table):
            tabla += 1
            for n, fila in enumerate(bloque.rows, 1):
                celdas = [Celda(" ".join(c.text.split())) for c in fila.cells]
                filas.append(Fila(celdas, f"tabla {tabla}, fila {n}"))
        else:
            parrafo += 1
            for linea in bloque.text.splitlines():
                filas.append(Fila([Celda(t) for t in linea.split("\t")], f"párrafo {parrafo}"))

    # Muchos listados "en Word" son en realidad una foto pegada dentro del documento.
    fotos = [r.target_part.blob for r in documento.part.rels.values() if "image" in r.reltype]
    for n, contenido in enumerate(fotos, 1):
        with Image.open(io.BytesIO(contenido)) as imagen:
            if min(imagen.size) >= 300:  # más pequeña que eso es un logo
                filas += leer_imagen(imagen, motor, f"imagen {n}")
    return filas


def _leer_pdf(ruta: Path, motor: LectorImagen) -> list[Fila]:
    import pdfplumber

    filas: list[Fila] = []
    with pdfplumber.open(ruta) as pdf:
        for n, pagina in enumerate(pdf.pages, 1):
            lugar = f"página {n}"
            if _es_escaneada(pagina):
                filas += leer_imagen(_a_imagen(pagina), motor, lugar)
            else:
                filas += _leer_pagina_con_texto(pagina, lugar)
    return filas


def _a_imagen(pagina, resolucion: int = 300) -> Image.Image:
    return pagina.to_image(resolution=resolucion, antialias=True).original


def paginas_como_imagenes(
    ruta: Path, paginas: list[int], resolucion: int = 300
) -> dict[int, Image.Image]:
    """Páginas de un PDF como imágenes, contando desde 1."""
    import pdfplumber

    with pdfplumber.open(ruta) as pdf:
        fuera = [n for n in paginas if not 1 <= n <= len(pdf.pages)]
        if fuera:
            raise ValueError(f"el PDF tiene {len(pdf.pages)} páginas; no existe la {fuera[0]}")
        return {n: _a_imagen(pdf.pages[n - 1], resolucion) for n in paginas}


def _es_escaneada(pagina) -> bool:
    """Una página escaneada es una foto grande, o una hoja de la que no sale texto."""
    area = pagina.width * pagina.height
    foto_grande = any(
        (i["x1"] - i["x0"]) * (i["bottom"] - i["top"]) > area / 2 for i in pagina.images
    )
    return foto_grande or (len(pagina.chars) < 10 and bool(pagina.images or pagina.curves))


def _leer_pagina_con_texto(pagina, lugar: str) -> list[Fila]:
    tablas = [t for t in pagina.find_tables() if len(t.rows[0].cells) > 1]

    def fuera_de_tablas(objeto) -> bool:
        x, y = (objeto["x0"] + objeto["x1"]) / 2, (objeto["top"] + objeto["bottom"]) / 2
        return not any(
            x0 <= x <= x1 and arriba <= y <= abajo
            for x0, arriba, x1, abajo in (t.bbox for t in tablas)
        )

    # Se guarda la altura de cada fila para devolverlas en el orden en que se leen.
    con_altura: list[tuple[float, list[Celda]]] = []
    for tabla in tablas:
        for fila, textos in zip(tabla.rows, tabla.extract(), strict=True):
            celdas = [Celda(" ".join((t or "").split())) for t in textos]
            con_altura.append((fila.bbox[1], celdas))
    palabras = pagina.filter(fuera_de_tablas).extract_words(keep_blank_chars=True)
    renglones: list[tuple[float, list[Celda]]] = []
    for p in sorted(palabras, key=lambda p: (p["top"], p["x0"])):
        celda = Celda(p["text"].strip(), 1.0, p["x0"], p["x1"])
        if renglones and p["top"] - renglones[-1][0] <= 3:
            renglones[-1][1].append(celda)
        else:
            renglones.append((p["top"], [celda]))
    for altura, celdas in renglones:
        con_altura.append((altura, sorted(celdas, key=lambda c: c.x0)))

    con_altura.sort(key=lambda f: f[0])
    return [Fila(celdas, f"{lugar}, renglón {n}") for n, (_, celdas) in enumerate(con_altura, 1)]


def _leer_excel(ruta: Path, motor: LectorImagen) -> list[Fila]:
    from openpyxl import load_workbook

    def a_texto(valor) -> str:
        if isinstance(valor, float) and valor.is_integer():
            valor = int(valor)  # Excel puede guardar la cédula como 1047382910.0
        return "" if valor is None else str(valor).strip()

    libro = load_workbook(ruta, data_only=True)  # data_only: el resultado, no la fórmula
    return [
        Fila([Celda(a_texto(v)) for v in valores], f"pestaña {hoja.title}, fila {n}")
        for hoja in libro.worksheets
        for n, valores in enumerate(hoja.iter_rows(values_only=True), 1)
    ]


def _leer_texto(ruta: Path, motor: LectorImagen) -> list[Fila]:
    contenido = ruta.read_bytes()
    try:
        texto = contenido.decode("utf-8-sig")
    except UnicodeDecodeError:
        texto = contenido.decode("cp1252", errors="replace")  # lo que guarda Excel en Windows
    if ruta.suffix.lower() == ".csv":
        separador = max(";,\t", key=texto.count)
        renglones = csv.reader(io.StringIO(texto), delimiter=separador)
    else:
        renglones = ([linea] for linea in texto.splitlines())
    return [Fila([Celda(t.strip()) for t in r], f"línea {n}") for n, r in enumerate(renglones, 1)]


def _leer_foto(ruta: Path, motor: LectorImagen) -> list[Fila]:
    with Image.open(ruta) as imagen:
        paginas = getattr(imagen, "n_frames", 1)  # un .tif puede traer varias hojas
        filas: list[Fila] = []
        for n in range(paginas):
            imagen.seek(n)
            filas += leer_imagen(imagen, motor, f"página {n + 1}" if paginas > 1 else "")
        return filas


LECTORES = {
    ".docx": _leer_word,
    ".pdf": _leer_pdf,
    ".xlsx": _leer_excel,
    ".csv": _leer_texto,
    ".txt": _leer_texto,
} | dict.fromkeys((".jpg", ".jpeg", ".png", ".webp", ".bmp", ".tif", ".tiff"), _leer_foto)
