"""Crea listados inventados, uno por cada forma en que llegan los archivos.

Los nombres y los números son ficticios. Para regenerarlos: python samples/generar.py
"""

from pathlib import Path

import reportlab
from docx import Document
from openpyxl import Workbook
from PIL import Image, ImageDraw, ImageFilter, ImageFont
from reportlab.lib.pagesizes import letter
from reportlab.lib.styles import getSampleStyleSheet
from reportlab.lib.utils import ImageReader
from reportlab.pdfgen import canvas
from reportlab.platypus import Paragraph, SimpleDocTemplate, Table

BASE = Path(__file__).parent / "listados"
LETRA = Path(reportlab.__file__).parent / "fonts" / "Vera.ttf"  # tiene tildes
GRILLA = [("GRID", (0, 0), (-1, -1), 0.5, "black")]


def word() -> None:
    doc = Document()
    doc.add_paragraph("Líder: Marta Gómez Prueba")
    filas = [
        ("No.", "Nombres", "Apellidos", "Cédula", "Celular", "Puesto de votación"),
        ("1", "Ana María", "Ruiz Ficticia", "1.900.000.101", "3000000001", "IE Ejemplo Uno"),
        ("2", "José", "Núñez Inventado", "9.000.102", "300 000 0002", "IE Ejemplo Uno"),
        ("3", "Carlos", "Peña Modelo", "3000000003", "", "IE Ejemplo Dos"),  # celular
        ("4", "Luz", "Díaz Muestra", "", "3000000004", "IE Ejemplo Dos"),  # sin cédula
        ("5", "", "", "", "", ""),
    ]
    tabla = doc.add_table(rows=0, cols=6)
    for fila in filas:
        for celda, texto in zip(tabla.add_row().cells, fila, strict=True):
            celda.text = texto
    doc.save(BASE / "listado-word.docx")


def word_con_parrafos() -> None:
    doc = Document()
    doc.add_paragraph("Apoyos del barrio Ejemplo, reunión del 12/05/2027")
    for linea in (
        "1. Rosa Elena Vega Ficticia, C.C. 1.900.000.201, cel 300 000 0021",
        "2. 80000202 - Iván Mora Inventado - Puesto: IE Ejemplo Tres",
        "3. Pedro Rojas Modelo 190000020",  # le falta un dígito
    ):
        doc.add_paragraph(linea)
    carpeta = BASE / "Julio Castro Prueba"  # aquí el líder lo da la carpeta
    carpeta.mkdir(exist_ok=True)
    doc.save(carpeta / "listado-parrafos.docx")


def pdf_con_texto() -> None:
    filas = [["Cédula", "Nombre completo", "Puesto"]]
    filas += [
        [f"1900000{300 + i}", f"Persona Ficticia {n}", "IE Ejemplo"]
        for i, n in enumerate(("Alfa", "Beta", "Gama", "Delta"), 1)
    ]
    estilo = getSampleStyleSheet()["Normal"]
    SimpleDocTemplate(str(BASE / "listado-pdf.pdf"), pagesize=letter, invariant=1).build(
        [Paragraph("Líder: Nubia Ortiz Prueba", estilo), Table(filas, style=GRILLA)]
    )


def excel() -> None:
    libro = Workbook()
    hoja = libro.active
    for fila in (
        ("Documento", "Nombre y apellido", "Líder"),
        (1900000401, "Sara León Ficticia", "Raúl Paz Prueba"),
        (1900000101, "Ana María Ruiz Ficticia", "Raúl Paz Prueba"),  # repetida: está en el Word
        (12345, "Hugo Cano Inventado", "Raúl Paz Prueba"),  # muy corta
    ):
        hoja.append(fila)
    libro.save(BASE / "listado-excel.xlsx")


def planilla() -> Image.Image:
    """Una planilla impresa y fotografiada: un poco torcida y un poco borrosa."""
    imagen = Image.new("RGB", (1500, 900), "white")
    lapiz = ImageDraw.Draw(imagen)
    letra = ImageFont.truetype(str(LETRA), 28)
    lapiz.text((60, 40), "Líder: Elsa Marín Prueba", "black", letra)
    filas = [("No.", "NOMBRE", "CEDULA", "PUESTO")]
    filas += [
        (str(i), f"PERSONA {n} FICTICIA", c, "IE EJEMPLO")
        for i, (n, c) in enumerate(
            (
                ("ROJO", "1.900.000.501"),
                ("VERDE", "1.900.000.502"),
                ("AZUL", "45.000.503"),
                ("BLANCO", "1.900.000.504"),
                ("NEGRO", "190.000.050"),  # 9 dígitos
            ),
            1,
        )
    ]
    for n, fila in enumerate(filas):
        y = 130 + n * 100
        lapiz.rectangle((50, y, 1450, y + 100), outline="black", width=2)
        for x, texto in zip((70, 180, 720, 1080), fila, strict=True):
            lapiz.text((x, y + 32), texto, "black", letra)
    for x in (160, 700, 1060):
        lapiz.line((x, 130, x, 730), "black", 2)
    return imagen.rotate(1.5, expand=True, fillcolor="white").filter(ImageFilter.GaussianBlur(1))


def pdf_escaneado() -> None:
    lienzo = canvas.Canvas(str(BASE / "listado-escaneado.pdf"), pagesize=(750, 450), invariant=1)
    lienzo.drawImage(ImageReader(planilla()), 0, 0, 750, 450)
    lienzo.save()


if __name__ == "__main__":
    BASE.mkdir(exist_ok=True)
    word()
    word_con_parrafos()
    pdf_con_texto()
    excel()
    planilla().save(BASE / "foto-planilla.jpg", quality=80)
    pdf_escaneado()
    (BASE / "listado-viejo.doc").write_bytes(b"formato antiguo de Word: no soportado\n")
