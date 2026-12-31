"""Para qué campaña es cada listado: el cargo y el candidato, en el nombre de la carpeta.

Un mismo líder puede traer un listado para un edil y otro para un gobernador. Cada campaña tiene su
carpeta, con sus líderes, sus entregas y su registro, y lo de una no se compara con lo de otra.
"""

from pathlib import Path

from .reglas import normalizar

CARGOS = {
    "Edil": ("edil", "ediles", "jal"),
    "Concejo": ("concejo", "consejo", "concejal"),
    "Alcaldía": ("alcaldia", "alcalde", "alcaldesa"),
    "Asamblea": ("asamblea", "diputado", "diputada"),
    "Gobernación": ("gobernacion", "gobernador", "gobernadora"),
}


# Para mostrar la plataforma: el cargo se escoge en vivo, así que no compite con ninguna campaña.
DEMOSTRACION = "Demostración"


def nombre_de_campana(texto: str) -> str | None:
    """De "consejo Ana Ruiz" a "Concejo - Ana Ruiz". Nada, si falta el cargo o el candidato."""
    if normalizar(texto) == normalizar(DEMOSTRACION):
        return DEMOSTRACION
    palabras = texto.replace("-", " ").split()
    if len(palabras) < 2:
        return None
    escrito = normalizar(palabras[0])
    cargo = next((c for c, formas in CARGOS.items() if escrito in formas), None)
    return f"{cargo} - {' '.join(palabras[1:])}" if cargo else None


def cargo_de(campana: str) -> str:
    """Nada, si es la de demostración."""
    nombre = nombre_de_campana(campana)
    return "" if nombre == DEMOSTRACION else nombre.split(" - ")[0]


def campanas(raiz: Path) -> list[str]:
    """Las que ya se crearon en Listados."""
    return sorted(r.name for r in raiz.iterdir() if r.is_dir() and nombre_de_campana(r.name))


def buscar_campana(raiz: Path, texto: str) -> str | None:
    """La campaña ya creada que corresponde a ese texto. No adivina: si no está, no hay."""
    buscada = normalizar(nombre_de_campana(texto) or "")
    if not buscada:
        return None
    return next((c for c in campanas(raiz) if normalizar(nombre_de_campana(c)) == buscada), None)


def crear_campana(raiz: Path, texto: str, ventanilla: str) -> str:
    nombre = nombre_de_campana(texto)
    if not nombre:
        raise ValueError(
            f'"{texto}" no dice el cargo y el candidato. Ejemplo: "Edil - Ana Ruiz". '
            f"Cargos: {', '.join(CARGOS)}"
        )
    nombre = buscar_campana(raiz, nombre) or nombre
    (raiz / nombre).mkdir(parents=True, exist_ok=True)
    (raiz / ventanilla / nombre).mkdir(parents=True, exist_ok=True)
    return nombre


def carpeta_de_campana(raiz: Path, entrega: Path) -> Path:
    """La carpeta de la campaña a la que pertenece una entrega."""
    partes = entrega.relative_to(raiz).parts
    if len(partes) < 3 or not nombre_de_campana(partes[0]):
        raise ValueError(
            f'la entrega "{entrega.relative_to(raiz)}" no está dentro de una campaña. '
            "Hay que preguntar para quién es y ponerla en su carpeta"
        )
    return raiz / partes[0]
