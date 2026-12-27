import pytest

from validador.respuesta import Contenido, bloqueada, entender

VACIA = Contenido(lineas=("Si no aparece en el censo, acérquese a una oficina.",))
VOTA = {"departamento": "BOLIVAR", "municipio": "CARTAGENA", "puesto": "COLEGIO DE PRUEBA"}


@pytest.mark.parametrize(
    "contenido",
    [
        Contenido(
            filas=(
                ("NUIP", "DEPARTAMENTO", "MUNICIPIO", "PUESTO"),
                ("1900000101", "BOLIVAR", "CARTAGENA", "COLEGIO DE PRUEBA"),
            )
        ),
        Contenido(
            filas=(
                ("Departamento", "BOLIVAR"),
                ("Municipio", "CARTAGENA"),
                ("Puesto de votación:", "COLEGIO DE  PRUEBA"),
            )
        ),
        Contenido(
            lineas=("Departamento: BOLIVAR", "Municipio: CARTAGENA", "Puesto: COLEGIO DE PRUEBA")
        ),
    ],
)
def test_entiende_la_respuesta_aunque_cambie_la_presentacion(contenido):
    respuesta = entender(VACIA, contenido)

    assert respuesta.resultado == "EN_CENSO"
    assert VOTA.items() <= respuesta.datos.items()


def test_un_aviso_que_ya_estaba_no_es_la_respuesta():
    assert entender(VACIA, VACIA) is None

    ahora = Contenido(lineas=(*VACIA.lineas, "El documento no se encuentra en el censo."))
    respuesta = entender(VACIA, ahora)
    assert respuesta.resultado == "FUERA_DEL_CENSO"
    assert respuesta.novedad == "El documento no se encuentra en el censo."


def test_una_tabla_a_medias_no_es_una_respuesta():
    assert entender(VACIA, Contenido(filas=(("Departamento", "BOLIVAR"), ("Mesa", "4")))) is None


def test_reconoce_un_bloqueo():
    assert bloqueada(Contenido(lineas=("Access Denied",)))
    assert not bloqueada(VACIA)
