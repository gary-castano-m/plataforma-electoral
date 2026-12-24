"""Dibuja la planilla de registro de apoyos y el material para probarla.

    python generar.py            # deja los archivos en planilla/imprimibles/

Todas las medidas están en milímetros y se cuentan desde la esquina superior izquierda, como se
mira una hoja. Reportlab cuenta desde abajo; esa conversión vive solo en la clase Hoja.
"""

import json
from pathlib import Path

from reportlab.lib.colors import HexColor, white
from reportlab.lib.pagesizes import landscape, letter
from reportlab.lib.styles import ParagraphStyle
from reportlab.lib.units import mm
from reportlab.pdfgen.canvas import Canvas
from reportlab.platypus import Paragraph

VERSION = "v2"  # la v1 es la del Anexo F del proyecto de investigación
CARPETA = Path(__file__).parent / "imprimibles"

TAMANO = landscape(letter)
ANCHO, ALTO = TAMANO[0] / mm, TAMANO[1] / mm
MARGEN = 8.0
UTIL = ANCHO - 2 * MARGEN

# --- La tabla ---
FILAS = 15
CASILLAS = 10  # una cédula tiene como máximo 10 dígitos
TABLA_Y = 46.5
ALTO_FILA = 8.8
# Lo que queda libre a la derecha es la firma.
COL_NUMERO, COL_NOMBRE, COL_CEDULA, COL_CELULAR, COL_PUESTO = 7.0, 75.0, 78.0, 31.0, 40.0
LADO = 6.8  # lado de cada casilla
PASO = 7.6  # de una casilla a la siguiente
CEDULA_X = MARGEN + COL_NUMERO + COL_NOMBRE
CELULAR_X = CEDULA_X + COL_CEDULA
PUESTO_X = CELULAR_X + COL_CELULAR
FIRMA_X = PUESTO_X + COL_PUESTO
CASILLAS_X = CEDULA_X + (COL_CEDULA - (PASO * (CASILLAS - 1) + LADO)) / 2

# --- Las marcas de las esquinas ---
# Son marcadores ArUco (diccionario 4x4_50, números 0 a 3). Sirven para dos cosas: enderezar la
# foto y saber que la hoja es de las nuestras. 1 = blanco, 0 = negro.
LADO_MARCA = 9.0
MARCAS = {
    0: ("sup_izq", "1011 0101 0011 0010"),
    1: ("sup_der", "0000 1111 1001 1010"),
    2: ("inf_der", "0011 0011 0010 1101"),
    3: ("inf_izq", "1001 1001 0100 0110"),
}

TINTA = HexColor("#14213D")
GRIS = HexColor("#5B6475")
# Las casillas van en celeste a propósito: el computador puede borrar ese color y dejar solo el
# bolígrafo. En negro, el borde de una casilla se confunde con un 1.
CELESTE = HexColor("#7FC4EA")

AUTORIZACION = [
    "Al firmar mi renglón autorizo, de forma previa, expresa e informada, al responsable indicado "
    "aquí para recolectar, guardar y usar mi nombre, cédula y firma y, si los escribí, mi celular "
    "y mi puesto de votación. La finalidad es verificar mi inscripción en la Registraduría, "
    "organizar los apoyos de la campaña por líder y puesto, y contactarme sobre ella.",
    "Estar en este listado puede revelar mi afinidad política, que es un <b>dato sensible: no "
    "estoy obligado a entregarlo ni a firmar</b>. Los datos los puede guardar una plataforma por "
    "encargo del responsable. No se venden y se eliminan al terminar la campaña. Puedo "
    "conocerlos, corregirlos, pedir que los borren, retirar esta autorización y quejarme ante "
    "la SIC.",
]


def posicion_marcas() -> dict[int, tuple[float, float]]:
    """Esquina superior izquierda de cada marca."""
    izq, der = MARGEN, ANCHO - MARGEN - LADO_MARCA
    sup, inf = MARGEN, ALTO - MARGEN - LADO_MARCA
    return {0: (izq, sup), 1: (der, sup), 2: (der, inf), 3: (izq, inf)}


def casilla(fila: int, digito: int) -> tuple[float, float]:
    """Esquina superior izquierda de una casilla. Fila y dígito se cuentan desde 0."""
    return CASILLAS_X + PASO * digito, TABLA_Y + ALTO_FILA * fila + (ALTO_FILA - LADO) / 2


def medidas() -> dict:
    """Lo que necesita un programa para saber dónde está cada cosa en la hoja."""
    return {
        "version": VERSION,
        "unidad": "mm desde la esquina superior izquierda",
        "hoja": [round(ANCHO, 2), round(ALTO, 2)],
        "marcas": {
            "diccionario": "ArUco 4x4_50",
            "lado": LADO_MARCA,
            "posicion": {str(i): [round(v, 2) for v in p] for i, p in posicion_marcas().items()},
        },
        "casillas": {
            "filas": FILAS,
            "digitos": CASILLAS,
            "lado": LADO,
            "primera": [round(v, 2) for v in casilla(0, 0)],
            "paso_x": PASO,
            "paso_y": ALTO_FILA,
        },
        "columnas": {
            nombre: {"x": round(x, 2), "ancho": round(ancho, 2)}
            for nombre, x, ancho in (
                ("nombre", MARGEN + COL_NUMERO, COL_NOMBRE),
                ("cedula", CEDULA_X, COL_CEDULA),
                ("celular", CELULAR_X, COL_CELULAR),
                ("puesto", PUESTO_X, COL_PUESTO),
                ("firma", FIRMA_X, MARGEN + UTIL - FIRMA_X),
            )
        },
        "tabla": {"y": TABLA_Y, "alto_fila": ALTO_FILA},
    }


class Hoja:
    """Un lienzo que mide en milímetros desde arriba."""

    def __init__(self, canvas: Canvas):
        self.c = canvas

    def rect(self, x, y, ancho, alto, borde=TINTA, relleno=None, grosor=0.5, radio=0.0):
        self.c.setLineWidth(grosor)
        if borde:
            self.c.setStrokeColor(borde)
        if relleno:
            self.c.setFillColor(relleno)
        self.c.roundRect(
            x * mm, (ALTO - y - alto) * mm, ancho * mm, alto * mm, radio * mm,
            stroke=int(borde is not None), fill=int(relleno is not None),
        )  # fmt: skip

    def linea(self, x1, y1, x2, y2, color=TINTA, grosor=0.5):
        self.c.setStrokeColor(color)
        self.c.setLineWidth(grosor)
        self.c.line(x1 * mm, (ALTO - y1) * mm, x2 * mm, (ALTO - y2) * mm)

    def texto(self, x, y, texto, tam=8.0, negrita=False, color=TINTA, centrado=False):
        """`y` es la línea donde se apoyan las letras."""
        self.c.setFont("Helvetica-Bold" if negrita else "Helvetica", tam)
        self.c.setFillColor(color)
        dibujar = self.c.drawCentredString if centrado else self.c.drawString
        dibujar(x * mm, (ALTO - y) * mm, texto)

    def parrafo(self, x, y, ancho, texto, tam=7.5, interlinea=1.22) -> float:
        """Escribe un párrafo y devuelve la altura a la que terminó."""
        estilo = ParagraphStyle(
            "p", fontName="Helvetica", fontSize=tam, leading=tam * interlinea, textColor=TINTA
        )
        p = Paragraph(texto, estilo)
        _, alto = p.wrap(ancho * mm, ALTO * mm)
        p.drawOn(self.c, x * mm, (ALTO - y) * mm - alto)
        return y + alto / mm


def dibujar_marcas(h: Hoja) -> None:
    modulo = LADO_MARCA / 6  # 4 cuadritos de dibujo y uno de borde negro a cada lado
    for i, (x, y) in posicion_marcas().items():
        h.rect(x, y, LADO_MARCA, LADO_MARCA, borde=None, relleno=HexColor("#000000"))
        for f, renglon in enumerate(MARCAS[i][1].split()):
            for c, valor in enumerate(renglon):
                if valor == "1":
                    h.rect(x + modulo * (c + 1), y + modulo * (f + 1), modulo, modulo,
                           borde=None, relleno=white)  # fmt: skip


def dibujar_campos(h: Hoja, y: float, alto: float, campos: list[tuple[str, float]]) -> None:
    x = MARGEN
    for i, (titulo, ancho) in enumerate(campos):
        if i:
            h.linea(x, y, x, y + alto, GRIS, 0.4)
        h.texto(x + 1.5, y + 3.2, titulo, 7, color=GRIS)
        x += ancho


def dibujar_planilla(c: Canvas, prueba: bool = False) -> None:
    h = Hoja(c)
    dibujar_marcas(h)

    # Encabezado, entre las dos marcas de arriba
    h.texto(MARGEN + 13, 14.6, "Planilla de registro de apoyos", 15, negrita=True)
    h.texto(107, 14.2, "En la foto deben verse los cuatro cuadros negros.", 7.5, color=GRIS)
    if prueba:
        h.rect(178, 9, 77, 7.6, borde=None, relleno=TINTA, radio=1)
        h.texto(216.5, 14, "PRUEBA: SOLO DATOS INVENTADOS", 9.5, True, white, centrado=True)
    else:
        h.texto(185, 14.2, "Hoja ______ de ______     Código ______________", 8)

    # Quién recogió los apoyos
    h.rect(MARGEN, 19, UTIL, 10, grosor=0.7, radio=1)
    dibujar_campos(h, 19, 10, [
        ("Nombre del líder o sublíder", 72), ("Su cédula", 34), ("Su celular", 34),
        ("Si es sublíder, ¿de qué líder?", 60), ("Campaña", 38), ("Fecha", 0),
    ])  # fmt: skip

    # Cómo se llena, con un ejemplo
    h.parrafo(
        MARGEN, 30.4, 78,
        "<b>Bolígrafo negro y MAYÚSCULAS.</b> En la cédula, un número por casilla, sin puntos, "
        "empezando en la primera. Si sobran, van vacías al final.",
        7.3, 1.15,
    )  # fmt: skip
    h.texto(CEDULA_X + 1, 34, "Ejemplo:", 7.5, color=GRIS)
    h.texto(CEDULA_X + 1, 37, "45.000.503", 7.5, color=GRIS)
    for i, d in enumerate("45000503  "):
        x = CEDULA_X + 16.5 + i * 6.05
        h.rect(x, 31, 5.4, 6.4, CELESTE, grosor=0.8)
        h.texto(x + 2.7, 35.9, d, 12, centrado=True)
    h.parrafo(
        CELULAR_X + 2, 30.4, MARGEN + UTIL - CELULAR_X - 2,
        "<b>Lo indispensable es el nombre y la cédula.</b> Si la persona no quiere dar su celular "
        "o no sabe su puesto, deje el espacio vacío: el registro sirve igual.",
        7.3, 1.15,
    )  # fmt: skip

    # Tabla
    fin = TABLA_Y + ALTO_FILA * FILAS
    h.rect(MARGEN, TABLA_Y - 6, UTIL, 6, relleno=TINTA)
    h.texto(MARGEN + COL_NUMERO / 2, TABLA_Y - 2, "N.º", 7.5, True, white, centrado=True)
    for x, titulo in (
        (MARGEN + COL_NUMERO + 2, "Nombres y apellidos"),
        (CASILLAS_X, "Cédula (un número por casilla)"),
        (CELULAR_X + 1.5, "Celular (opcional)"),
        (PUESTO_X + 1.5, "Puesto de votación (opc.)"),
        (FIRMA_X + 1.5, "Firma (autorizo)"),
    ):
        h.texto(x, TABLA_Y - 2, titulo, 8, True, white)
    for f in range(FILAS):
        y = TABLA_Y + ALTO_FILA * f
        h.linea(MARGEN, y + ALTO_FILA, MARGEN + UTIL, y + ALTO_FILA, GRIS, 0.4)
        h.texto(MARGEN + COL_NUMERO / 2, y + 5.4, str(f + 1), 8, True, centrado=True)
        for d in range(CASILLAS):
            h.rect(*casilla(f, d), LADO, LADO, CELESTE, grosor=0.9, radio=0.5)
    for x in (MARGEN + COL_NUMERO, CEDULA_X, CELULAR_X, PUESTO_X, FIRMA_X):
        h.linea(x, TABLA_Y, x, fin, GRIS, 0.4)
    h.rect(MARGEN, TABLA_Y, UTIL, fin - TABLA_Y, grosor=0.7)

    # Autorización, entre las dos marcas de abajo
    x, y = MARGEN + LADO_MARCA + 3, fin + 2
    ancho_caja = ANCHO - 2 * x
    h.rect(x, y, ancho_caja, ALTO - MARGEN - y, grosor=0.7, radio=1)
    h.texto(x + 2, y + 4,
            "Autorización para el tratamiento de datos personales (Ley 1581 de 2012)", 8, True)  # fmt: skip
    ancho = 80.0
    for i, texto in enumerate(AUTORIZACION):
        h.parrafo(x + 2 + i * (ancho + 3), y + 5, ancho, texto, 7, 1.14)
    x += 2 * (ancho + 3) + 2
    for i, renglon in enumerate((
        "Responsable: _______________________________",
        "C.C./NIT: _________________________________",
        "Contacto y política de datos: _________________",
        "Líder: declaro que cada persona firmó por sí",
        "misma y es mayor de edad.",
        "Firma: ____________________________________",
    )):  # fmt: skip
        h.texto(x, y + 4 + i * 4.1, renglon, 7)
    h.texto(MARGEN + LADO_MARCA / 2, ALTO - MARGEN - LADO_MARCA - 2, VERSION, 6.5,
            color=GRIS, centrado=True)  # fmt: skip
    c.showPage()


# Datos inventados: los campos de cada renglón se combinaron al azar. Las cédulas de 10 dígitos
# están en 1.9xx.xxx.xxx, como los demás ejemplos del proyecto. Las cortas pueden existir, pero no
# con ese nombre. Hay celulares y puestos vacíos a propósito: en la vida real van a faltar.
PRUEBA = [
    ("ANA MARÍA PÉREZ PRUEBA", "1904718263", "300 000 0147", "COLEGIO LA PRUEBA"),
    ("LUIS CARLOS GÓMEZ DÍAZ", "45000713", "", ""),
    ("ROSA ELENA TORRES MUÑOZ", "1957306841", "300 000 0258", ""),
    ("JOSÉ IGNACIO RUIZ PEÑA", "1911170477", "", "ESCUELA EL EJEMPLO"),
    ("CARMEN JULIA OSPINO VEGA", "1986625093", "", ""),
    ("PEDRO PABLO MARTÍNEZ LEÓN", "9000164", "300 000 0369", "COLEGIO LA PRUEBA"),
    ("YOLANDA BEATRIZ CASTRO GIL", "1935849720", "", ""),
    ("ÁLVARO JOSÉ NÚÑEZ SIERRA", "1900010101", "300 000 0471", ""),
    ("LUZ DARY HERRERA PÁJARO", "1972581436", "", "ESCUELA EL EJEMPLO"),
    ("WILLIAM ENRIQUE ZÚÑIGA MEJÍA", "73000895", "", ""),
    ("KATHERINE JOHANA ROJAS ARIZA", "1968094752", "300 000 0582", "COLEGIO LA PRUEBA"),
    ("MIGUEL ÁNGEL BLANCO CUETO", "1943327568", "", ""),
    ("DIANA PATRICIA VILLA HOYOS", "1929460385", "300 000 0693", ""),
    ("HERNÁN DARÍO QUINTERO SOTO", "1977741171", "", ""),
    ("GLORIA INÉS FUENTES BARRIOS", "1950832649", "300 000 0714", "ESCUELA EL EJEMPLO"),
]


def con_puntos(cedula: str) -> str:
    return f"{int(cedula):,}".replace(",", ".")


def dibujar_instrucciones(c: Canvas) -> None:
    h = Hoja(c)
    x, ancho = 20.0, ANCHO - 40
    h.texto(x, 20, "Prueba: ¿se lee mejor la planilla o una hoja común?", 16, negrita=True)
    y = h.parrafo(
        x, 23, ancho,
        "Los mismos 15 registros se escriben dos veces, con la misma letra y el mismo bolígrafo. "
        "Así, si una hoja se lee mejor, la diferencia viene del formato y no de quién escribió.",
        9.5, 1.3,
    )  # fmt: skip
    pasos = [
        "Imprime la página 2 en tamaño carta horizontal, al 100 % (sin «ajustar a la página»).",
        "Copia los 15 registros en la planilla. Escribe a tu velocidad normal, no con letra "
        "bonita. Donde no hay celular o puesto, deja vacío. La firma puede ser un garabato.",
        "Copia los mismos 15 en una hoja común, como lo haría un líder.",
        "Toma una foto de cada hoja desde arriba y con buena luz. En la planilla deben verse los "
        "cuatro cuadros negros.",
        "Sube las dos fotos al proyecto. Si puedes, que otra persona haga lo mismo: con dos letras "
        "distintas el resultado vale más.",
    ]
    y += 2
    for i, paso in enumerate(pasos, 1):
        h.texto(x, y + 3.4, f"{i}.", 9.5, negrita=True)
        y = h.parrafo(x + 6, y, ancho - 6, paso, 9.5, 1.25) + 1
    y += 3
    columnas = (12, 98, 145, 185)
    h.rect(x, y, ancho, 6.5, relleno=TINTA)
    for dx, titulo in zip(columnas, ("Nombre", "Cédula", "Celular", "Puesto")):
        h.texto(x + dx, y + 4.5, titulo, 9, True, white)
    for i, (nombre, cedula, celular, puesto) in enumerate(PRUEBA, 1):
        base = y + 6.5 + i * 7.2
        h.texto(x + 2, base - 2.2, str(i), 9, color=GRIS)
        h.texto(x + columnas[0], base - 2.2, nombre, 10)
        h.texto(x + columnas[1], base - 2.2, con_puntos(cedula), 10.5, negrita=True)
        h.texto(x + columnas[2], base - 2.2, celular, 10)
        h.texto(x + columnas[3], base - 2.2, puesto, 10)
        h.linea(x, base, x + ancho, base, GRIS, 0.3)
    c.showPage()


def generar(carpeta: Path = CARPETA) -> None:
    carpeta.mkdir(parents=True, exist_ok=True)

    def lienzo(archivo: str, titulo: str) -> Canvas:
        # invariant: el mismo código produce siempre el mismo archivo, sin la fecha adentro.
        c = Canvas(str(carpeta / archivo), pagesize=TAMANO, invariant=1)
        c.setTitle(titulo)
        c.setAuthor("Gary Castaño")
        return c

    c = lienzo("planilla-de-apoyos.pdf", "Planilla de registro de apoyos")
    dibujar_planilla(c)
    c.save()

    c = lienzo("prueba-de-lectura.pdf", "Prueba de lectura con datos inventados")
    dibujar_instrucciones(c)
    dibujar_planilla(c, prueba=True)
    c.save()

    texto = json.dumps(medidas(), ensure_ascii=False, indent=2) + "\n"
    (carpeta / "medidas.json").write_text(texto, encoding="utf-8")


if __name__ == "__main__":
    generar()
    print(f"Listo: {CARPETA}")
