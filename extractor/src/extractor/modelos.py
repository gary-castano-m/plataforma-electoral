"""Las piezas de datos que viajan entre los lectores, las reglas y la salida."""

from dataclasses import dataclass, field


@dataclass
class Celda:
    """Un pedazo de texto. Si vino de una imagen o un PDF, también dice en qué parte estaba."""

    texto: str
    confianza: float = 1.0  # 1.0 = texto digital; menos de 1.0 = qué tan seguro está el OCR
    x0: float | None = None
    x1: float | None = None
    y: float | None = None  # altura del centro, en la imagen


@dataclass
class Fila:
    """Un renglón del documento, sin importar si era Word, PDF, Excel o foto."""

    celdas: list[Celda]
    ubicacion: str  # "página 2, renglón 5": para que una persona lo encuentre
    de_imagen: bool = False
    sin_confianza: bool = False  # el lector no dice qué tan seguro está: revisar siempre
    sobre_titulos: bool = False  # está arriba de "NOMBRE | CÉDULA": membrete, líder, etc.

    @property
    def texto(self) -> str:
        return " | ".join(c.texto for c in self.celdas if c.texto)


@dataclass
class Registro:
    """Un apoyo extraído. Si `motivos` tiene algo, va a revisión humana."""

    cedula: str = ""
    nombre: str = ""
    lider: str = ""
    sublider: str = ""
    puesto: str = ""
    archivo: str = ""
    ubicacion: str = ""
    confianza: float = 1.0
    texto_original: str = ""
    motivos: list[str] = field(default_factory=list)
    mal_escrita: str = ""  # se leyó bien, pero quien la escribió puso un número imposible
    repetido: str = ""  # por qué no se vuelve a contar: ver repetidas.py
    ya_estaba: str = ""  # dónde lo había entregado antes

    @property
    def dudoso(self) -> bool:
        return bool(self.motivos)

    @property
    def lista(self) -> bool:
        return not (self.motivos or self.mal_escrita or self.repetido)
