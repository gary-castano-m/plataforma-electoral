"""Las reglas del negocio: qué es una cédula, qué es un nombre y qué es dudoso.

Este módulo no abre archivos ni sabe qué es un PDF. Solo recibe filas de texto, y por eso
se puede probar sin ningún documento de por medio.
"""

import re
import unicodedata
from difflib import SequenceMatcher

from .modelos import Celda, Fila, Registro

# Un dígito mal leído es la cédula de OTRA persona, así que aquí se es muy exigente. Aun así, con
# letra a mano no alcanza (ver las mediciones del README): por eso existe `confiar_ocr`.
CONFIANZA_MINIMA_CEDULA = 0.995
CONFIANZA_MINIMA_NOMBRE = 0.80

# Celular colombiano: 10 dígitos que empiezan por 3, con o sin +57.
CELULAR = re.compile(r"(?<!\d)(?:\+?57[\s-]?)?3\d{2}[\s.-]?\d{3}[\s.-]?\d{2}[\s.-]?\d{2}(?!\d)")
FECHA = re.compile(r"(?<!\d)\d{1,2}[/.-]\d{1,2}[/.-]\d{2,4}(?!\d)")
# Letras que el OCR suele confundir con números. Solo se usan para PROPONER una corrección.
CONFUNDIBLES = "OoQDlI|TSsbBZzgq"
CONFUSIONES = str.maketrans(CONFUNDIBLES, "0000111155682299")
# Un número limpio está solo: antes y después hay un espacio, un signo de puntuación o nada. Si
# tiene algo pegado ("19OO900101", "19?900101"), 900101 es un pedazo de otra cédula.
# Primero la forma con separador de miles (1.047.382.910) y después la corrida (1047382910).
NUMERO = re.compile(
    r"(?<![^\s,;:|()/-])"
    r"(?:(?<![.,])\d{1,3}([.,'’ ])\d{3}(?:\1\d{3})*(?![.,]\S)(?!\s(?=\S*\d)\S{1,3}(?!\S))|\d{5,})"
    r"(?![^\s.,;:|()/-])(?!\.\d)"
)
# "CC1900000101": la etiqueta pegada es lo único que se acepta junto al número.
ETIQUETA_PEGADA = re.compile(r"\b(?:c\.?\s?c|c[eé]dula|no|nro)[.:]*(?=\d)", re.IGNORECASE)
# Lo mismo, pero dejando que haya letras en el lugar de los números.
DIGITO = rf"[\d{CONFUNDIBLES}]"
CASI_NUMERO = re.compile(
    rf"(?<!{DIGITO})"
    rf"(?:{DIGITO}{{1,3}} {DIGITO}{{3}}(?: {DIGITO}{{3}})+|[\d{CONFUNDIBLES}.,]{{6,}})"
    rf"(?!{DIGITO})"
)

ETIQUETAS = re.compile(
    r"\b(?:c\.?\s?c\.?|c[eé]dula(?: de ciudadan[ií]a)?|documento|identificaci[oó]n|nombres?"
    r"|apellidos?|tel(?:[eé]fono)?|cel(?:ular)?|no|nro)\b\.?\s*:?",
    re.IGNORECASE,
)
# "l\S?der" y no "líder" porque el OCR a veces daña la í.
ENCABEZADO_LIDER = re.compile(
    r"^\W*(?:nombre\s+(?:del?\s+)?)?(sub\s?-?)?l\S?der\s*(?:\|\s*)?:\s*(?:\|\s*)?(.+)$"
    r"|^\W*(sub\s?-?)?l\S?der\s*\|\s*(.+)$",
    re.IGNORECASE,
)
PIE_DE_PAGINA = re.compile(r"^(total|firma|observaciones|p[aá]gina)\b", re.IGNORECASE)

# El orden importa: "Nombre del líder" debe caer en líder antes que en nombre.
COLUMNAS = [
    ("sublider", re.compile(r"\bsub ?lider\b")),
    ("lider", re.compile(r"\blider\b")),
    ("cedula", re.compile(r"^(?!tipo).*\b(cedula|cc|c c|documento|identificacion|nuip)\b")),
    ("puesto", re.compile(r"\b(puesto|lugar de votacion)\b")),
    ("nombre", re.compile(r"\bnombre")),  # sin \b al final: el OCR pega "NOMBREYAPELLIDOS"
    ("apellido", re.compile(r"\bapellidos?\b")),
]


def normalizar(texto: str) -> str:
    """'  CÉDULA N°: ' -> 'cedula n'. Sirve para comparar, no para mostrar."""
    sin_tildes = unicodedata.normalize("NFD", texto).encode("ascii", "ignore").decode()
    return re.sub(r"[^a-z0-9]+", " ", sin_tildes.lower()).strip()


def parecido(a: str, b: str) -> float:
    """De 0 a 1, sin contar tildes, mayúsculas ni espacios."""
    a, b = normalizar(a).replace(" ", ""), normalizar(b).replace(" ", "")
    if not a or not b:
        return 0.0
    # SequenceMatcher puede dar distinto según cuál va primero; se toma el más exigente.
    return min(SequenceMatcher(None, *par, autojunk=False).ratio() for par in ((a, b), (b, a)))


def revisar_cedula(cedula: str) -> str | None:
    """Devuelve el motivo de duda, o None si el número tiene forma de cédula."""
    n = len(cedula)
    if n == 10 and cedula.startswith("3"):
        return "parece un celular, no una cédula"
    if n < 6:
        return f"cédula muy corta ({n} dígitos)"
    if n == 9:
        return "cédula de 9 dígitos: puede faltar uno"
    if n > 10:
        return f"cédula muy larga ({n} dígitos)"
    if n == 10 and not cedula.startswith("1"):
        return "cédula de 10 dígitos que no empieza por 1"
    if cedula.startswith("0"):
        return "la cédula empieza por 0"
    return None


def buscar_numeros(texto: str) -> list[str]:
    """Números con cara de cédula dentro de un texto libre, ya sin puntos ni espacios."""
    limpio = ETIQUETA_PEGADA.sub(" ", FECHA.sub(" ", CELULAR.sub(" ", texto)))
    numeros = (re.sub(r"\D", "", m.group()) for m in NUMERO.finditer(limpio))
    return [n for n in numeros if len(n) >= 5]


def buscar_numeros_con_letras(texto: str) -> list[str]:
    """Pedazos como 19OO900101: casi todo números, con alguna letra metida."""
    return [
        m.group()
        for m in CASI_NUMERO.finditer(CELULAR.sub(" ", texto))
        if sum(c.isdigit() for c in m.group()) >= 4 and any(c in CONFUNDIBLES for c in m.group())
    ]


def leer_cedula(texto: str, es_columna: bool) -> tuple[str, str | None]:
    """Saca la cédula de un texto. Devuelve (cédula, motivo de duda)."""
    cedula, duda = _leer_cedula(texto, es_columna)
    if len(cedula) == 10 and cedula.startswith("7"):
        # Mucha gente hace el 1 con un gancho largo y parece un 7. Se propone, no se da por hecho.
        return "1" + cedula[1:], f"se leyó {cedula}, pero el primer número debe ser un 1"
    return cedula, duda


def _leer_cedula(texto: str, es_columna: bool) -> tuple[str, str | None]:
    # En la columna "Cédula" todo lo que hay es la cédula, aunque los puntos estén mal puestos.
    if es_columna and re.fullmatch(r"[\d.,'’\s-]+", texto):
        cedula = re.sub(r"\D", "", texto)
        return cedula, revisar_cedula(cedula)

    # Esto va ANTES de buscar números limpios: si hay letras metidas, un pedazo del número puede
    # tener forma de cédula por pura casualidad.
    for leido in buscar_numeros_con_letras(texto):
        propuesta = re.sub(r"\D", "", leido.translate(CONFUSIONES))
        return propuesta, f"se leyó «{leido}», hay letras entre los números"

    numeros = buscar_numeros(texto)
    if len(numeros) == 1:
        if es_columna and sum(c.isdigit() for c in texto) > len(numeros[0]):
            return numeros[0], "en la casilla de la cédula sobran números"
        if len(numeros[0]) == 6 and numeros[0] not in texto:
            # "1.9A0.900.101" deja suelto "900.101". Hay cédulas de 6 dígitos, pero son muy raras.
            return numeros[0], "puede ser solo el final de una cédula más larga"
        return numeros[0], revisar_cedula(numeros[0])
    if len(numeros) > 1:
        return "", "varios números posibles: " + ", ".join(numeros)
    if CELULAR.search(texto):
        return "", "solo trae celular, falta la cédula"
    return "", "falta la cédula o no se pudo leer"


def limpiar_nombre(texto: str) -> str:
    sin_numeros = re.sub(r"\d[\d.,'’/-]*", " ", ETIQUETAS.sub(" ", texto))
    solo_letras = re.sub(r"[^\w\s'’-]|_", " ", sin_numeros)
    return re.sub(r"\s+", " ", solo_letras).strip(" -'’").upper()


def revisar_nombre(nombre: str) -> str | None:
    if not nombre:
        return "falta el nombre"
    if len([p for p in nombre.split() if len(p) > 1]) < 2:
        return "nombre incompleto"
    return None


def buscar_columnas(fila: Fila) -> dict[str, list[int]]:
    """Si la fila es la de los títulos, dice qué dato hay en cada columna; si no, {}."""
    if buscar_numeros(fila.texto):
        return {}
    columnas: dict[str, list[int]] = {}
    for i, celda in enumerate(fila.celdas):
        titulo = normalizar(celda.texto)
        for campo, patron in COLUMNAS:
            if len(titulo) < 45 and patron.search(titulo):
                columnas.setdefault(campo, []).append(i)
                break
    completa = "cedula" in columnas and {"nombre", "apellido"} & columnas.keys()
    return columnas if completa else {}


def columna_de(celda: Celda, titulos: list[Celda]) -> int:
    """Debajo de qué título cae la celda, según su posición."""

    def distancia(i: int) -> float:
        t = titulos[i]
        # Las columnas "N°", "Z" o "M" son angostas: ahí no cabe un nombre ni una cédula.
        if len(normalizar(t.texto)) <= 2 and len(celda.texto) > 3:
            return float("inf")
        centros = abs((t.x0 + t.x1) - (celda.x0 + celda.x1)) / 2
        return min(abs(t.x0 - celda.x0), centros)

    return min(range(len(titulos)), key=distancia)


class Interprete:
    """Recorre las filas de UN archivo y las convierte en registros.

    Tiene memoria porque un listado se lee de arriba hacia abajo: el líder y los títulos de
    las columnas se escriben una vez y aplican para todo lo que viene después.
    """

    def __init__(self, archivo: str, lider_carpeta: str = "", confiar_ocr: bool = False):
        self.archivo = archivo
        self.lider = self.lider_carpeta = lider_carpeta
        self.falta_nombre_lider = False
        self.confiar_ocr = confiar_ocr
        self.sublider = ""
        self.titulos: list[Celda] = []
        self.columnas: dict[str, list[int]] = {}

    def interpretar(self, filas: list[Fila]) -> list[Registro]:
        return [r for fila in filas if (r := self._fila(fila))]

    def _fila(self, fila: Fila) -> Registro | None:
        if not fila.texto.strip():
            return None
        if fila.sobre_titulos:
            self.titulos, self.columnas = [], {}  # empieza otra planilla: olvida la anterior
        falta_nombre_lider, self.falta_nombre_lider = self.falta_nombre_lider, False
        if self._es_titulo(fila) or self._es_lider(fila) or PIE_DE_PAGINA.match(fila.texto):
            return None
        if falta_nombre_lider and fila.sobre_titulos:
            self.lider = limpiar_nombre(fila.celdas[0].texto) or self.lider
            return None
        valores = self._por_columnas(fila)
        registro = self._de_tabla(fila, valores) if valores else self._de_texto_libre(fila)
        if registro:
            registro.lider = registro.lider or self.lider
            registro.sublider = registro.sublider or self.sublider
            registro.archivo = self.archivo
            registro.ubicacion = fila.ubicacion
            registro.texto_original = fila.texto
            if fila.de_imagen and (fila.sin_confianza or not self.confiar_ocr):
                registro.motivos.append("leído de una imagen: confirma el número con el original")
        return registro

    def _es_titulo(self, fila: Fila) -> bool:
        columnas = buscar_columnas(fila)
        if columnas:
            self.columnas, self.titulos = columnas, fila.celdas
        return bool(columnas)

    def _es_lider(self, fila: Fila) -> bool:
        m = ENCABEZADO_LIDER.match(fila.texto)
        if not m:
            return False
        # Se corta donde empiece otro dato: "Marta Gómez | Barrio: ..." o "Marta Gómez Tel: ..."
        valor = re.split(r"\||\s\w+\s*:|\s{3,}", m.group(2) or m.group(4))[0]
        nombre = limpiar_nombre(valor)
        if m.group(1) or m.group(3):
            self.sublider = nombre
        else:
            self.lider, self.sublider = nombre or self.lider_carpeta, ""
            # En muchas planillas "LÍDER:" va arriba y el nombre se escribe en la línea de abajo.
            self.falta_nombre_lider = not nombre
        return True

    def _por_columnas(self, fila: Fila) -> list[Celda] | None:
        """Acomoda la fila debajo de los títulos. None si no pertenece a una tabla."""
        if not self.titulos:
            return None
        if all(c.x0 is None for c in fila.celdas):
            misma_tabla = len(fila.celdas) == len(self.titulos)
            return fila.celdas if misma_tabla and self.titulos[0].x0 is None else None
        if self.titulos[0].x0 is None:
            return None
        valores = [Celda("") for _ in self.titulos]
        for celda in fila.celdas:
            destino = valores[columna_de(celda, self.titulos)]
            destino.texto = f"{destino.texto} {celda.texto}".strip()
            destino.confianza = min(destino.confianza, celda.confianza)
        return valores

    def _de_tabla(self, fila: Fila, valores: list[Celda]) -> Registro | None:
        def juntar(*campos: str) -> Celda:
            celdas = [valores[i] for campo in campos for i in self.columnas.get(campo, [])]
            texto = " ".join(c.texto for c in celdas if c.texto)
            return Celda(texto, min((c.confianza for c in celdas if c.texto), default=1.0))

        cedula, nombre = juntar("cedula"), juntar("nombre", "apellido")
        nombre_limpio = limpiar_nombre(nombre.texto)
        if not cedula.texto and not nombre_limpio:
            # Un renglón vacío de la planilla suele traer solo su número: no es un apoyo.
            if not buscar_numeros(fila.texto):
                return None
        numero, duda = leer_cedula(cedula.texto, es_columna=True)
        if not cedula.texto:
            # El OCR a veces pega dos columnas: se rescata el número, pero lo mira una persona.
            numero, motivo = leer_cedula(fila.texto, es_columna=False)
            duda = "el número no estaba en la columna de cédula" if numero else motivo
        return self._armar(
            Celda(numero, cedula.confianza),
            Celda(nombre_limpio, nombre.confianza),
            duda,
            lider=limpiar_nombre(juntar("lider").texto),
            sublider=limpiar_nombre(juntar("sublider").texto),
            puesto=juntar("puesto").texto,
        )

    def _de_texto_libre(self, fila: Fila) -> Registro | None:
        texto = fila.texto
        puesto = ""
        if m := re.search(r"puesto(?: de votaci[oó]n)?\s*:\s*([^|,;]+)", texto, re.IGNORECASE):
            puesto, texto = m.group(1).strip(), texto.replace(m.group(), " ")
        # El número también separa: "45.000.001 Ana Ruiz, Olaya" -> ["Ana Ruiz", "Olaya"]
        sin_numeros = CELULAR.sub("|", texto)
        for leido in buscar_numeros_con_letras(sin_numeros):
            sin_numeros = sin_numeros.replace(leido, "|")
        partes = re.split(r"[|,;\t:]|\s[-–]\s", NUMERO.sub("|", sin_numeros))
        nombre = next((n for p in partes if len(n := limpiar_nombre(p)) > 2), "")

        cedula, duda = leer_cedula(texto, es_columna=False)
        if not cedula and duda and duda.startswith("falta"):
            sin_fechas = re.sub(r"\b(?:19|20)\d{2}\b", "", FECHA.sub("", texto))
            if sum(c.isdigit() for c in sin_fechas) < 6:
                return None  # un párrafo o un título cualquiera, no un apoyo
        confianza = min(c.confianza for c in fila.celdas)
        return self._armar(Celda(cedula, confianza), Celda(nombre, confianza), duda, puesto=puesto)

    @staticmethod
    def _armar(cedula: Celda, nombre: Celda, duda: str | None, **otros: str) -> Registro:
        motivos = [duda, revisar_nombre(nombre.texto)]
        if cedula.texto and cedula.confianza < CONFIANZA_MINIMA_CEDULA:
            motivos.append(f"el OCR no está seguro del número ({cedula.confianza:.1%})")
        if nombre.texto and nombre.confianza < CONFIANZA_MINIMA_NOMBRE:
            motivos.append(f"el OCR no está seguro del nombre ({nombre.confianza:.0%})")
        return Registro(
            cedula=cedula.texto,
            nombre=nombre.texto,
            confianza=min(cedula.confianza, nombre.confianza),
            motivos=[m for m in motivos if m],
            **otros,
        )
