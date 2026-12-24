"""Guarda la clave de la API de Claude en el almacén de contraseñas del sistema operativo.

    python -m extractor.clave            pide la clave, la prueba y la guarda
    python -m extractor.clave --borrar   la quita de este computador

En Windows queda en el Administrador de credenciales, cifrada con tu usuario. No se escribe en
ningún archivo del proyecto, así que no hay forma de subirla a GitHub por accidente.
"""

import argparse
import getpass

import anthropic
import keyring
from keyring.errors import PasswordDeleteError

SERVICIO = "plataforma-electoral"
CUENTA = "clave-api-claude"


def leer_clave() -> str | None:
    return keyring.get_password(SERVICIO, CUENTA)


def guardar_clave(clave: str) -> None:
    keyring.set_password(SERVICIO, CUENTA, clave)


def probar_clave(cliente: anthropic.Anthropic) -> str | None:
    """Devuelve qué pasó, o None si la clave sirve. Pedir la lista de modelos no cuesta nada."""
    try:
        cliente.models.list(limit=1)
    except (anthropic.AuthenticationError, anthropic.PermissionDeniedError):
        return "Claude no aceptó esa clave. Revisa que la copiaste completa o crea otra."
    except anthropic.APIConnectionError:
        return "No pude conectarme a internet para probar la clave."
    except anthropic.APIStatusError as error:
        return f"El servicio de Claude respondió con el error {error.status_code}."
    return None


def main() -> None:
    parser = argparse.ArgumentParser(prog="extractor.clave", description=__doc__)
    parser.add_argument("--borrar", action="store_true", help="quita la clave guardada")
    if parser.parse_args().borrar:
        try:
            keyring.delete_password(SERVICIO, CUENTA)
        except PasswordDeleteError:
            raise SystemExit("No había ninguna clave guardada.") from None
        print("Clave borrada de este computador.")
        return

    # getpass no muestra lo que se escribe: la clave no queda en la pantalla ni en el historial.
    clave = getpass.getpass("Pega la clave y presiona Enter (no se verá nada, es normal): ").strip()
    if not clave.startswith("sk-ant-"):
        raise SystemExit(
            "Eso no parece una clave de Claude: empiezan por sk-ant-. No guardé nada.\n"
            "Si pegaste con Ctrl+V, prueba con clic derecho."
        )
    if problema := probar_clave(anthropic.Anthropic(api_key=clave)):
        raise SystemExit(f"{problema} No guardé nada.")
    guardar_clave(clave)
    print("Listo: la clave funciona y quedó guardada en este computador.")


if __name__ == "__main__":
    main()
