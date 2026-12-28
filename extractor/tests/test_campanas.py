import pytest

from extractor.campanas import buscar_campana, campanas, crear_campana, nombre_de_campana


@pytest.mark.parametrize(
    ("texto", "nombre"),
    [
        ("Edil - Ana Ruiz", "Edil - Ana Ruiz"),
        ("consejo ana ruiz", "Concejo - ana ruiz"),
        ("GOBERNACION-Leo Paz", "Gobernación - Leo Paz"),
        ("demostracion", "Demostración"),
        ("Marta Gómez", None),
        ("Edil", None),
        ("", None),
    ],
)
def test_nombre_de_campana(texto, nombre):
    assert nombre_de_campana(texto) == nombre


def test_la_misma_campana_escrita_distinto_no_se_duplica(tmp_path):
    crear_campana(tmp_path, "Concejo - Eva Gil", "Por leer")
    assert crear_campana(tmp_path, "consejo EVA GIL", "Por leer") == "Concejo - Eva Gil"
    assert campanas(tmp_path) == ["Concejo - Eva Gil"]
    assert buscar_campana(tmp_path, "Concejal Eva Gil") == "Concejo - Eva Gil"
    assert buscar_campana(tmp_path, "Edil - Eva Gil") is None


def test_una_campana_sin_cargo_no_se_crea(tmp_path):
    with pytest.raises(ValueError, match="cargo y el candidato"):
        crear_campana(tmp_path, "Eva Gil", "Por leer")
    assert not list(tmp_path.iterdir())
