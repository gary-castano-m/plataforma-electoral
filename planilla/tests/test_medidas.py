"""Las medidas son un contrato: con ellas se recorta cada casilla en la foto."""

import json
import sys
from pathlib import Path

sys.path.insert(0, str(Path(__file__).parents[1]))
import generar as g


def test_la_cedula_mas_larga_cabe():
    assert g.CASILLAS == len("1047382910")


def test_las_casillas_quedan_dentro_de_su_columna_y_no_se_tocan():
    x0, _ = g.casilla(0, 0)
    x9, _ = g.casilla(0, g.CASILLAS - 1)
    assert x0 > g.CEDULA_X
    assert x9 + g.LADO < g.CEDULA_X + g.COL_CEDULA
    assert g.PASO > g.LADO
    assert g.ALTO_FILA > g.LADO


def test_la_tabla_no_tapa_las_marcas_de_abajo():
    fin_tabla = g.TABLA_Y + g.ALTO_FILA * g.FILAS
    assert fin_tabla < g.posicion_marcas()[2][1]


def test_los_datos_de_prueba_llenan_una_hoja_y_no_se_repiten():
    cedulas = [registro[1] for registro in g.PRUEBA]
    assert len(set(cedulas)) == g.FILAS
    assert set("".join(cedulas)) == set("0123456789")
    assert all(len(c) <= g.CASILLAS for c in cedulas)


def test_hay_registros_de_prueba_solo_con_nombre_y_cedula():
    """Celular y puesto son opcionales: la prueba tiene que incluir ese caso."""
    assert any(not celular and not puesto for _, _, celular, puesto in g.PRUEBA)
    assert all(nombre and cedula for nombre, cedula, _, _ in g.PRUEBA)


def test_los_imprimibles_guardados_estan_al_dia(tmp_path):
    """Si alguien cambia el diseño y olvida volver a generar, esta prueba avisa."""
    g.generar(tmp_path)
    guardadas = json.loads((g.CARPETA / "medidas.json").read_text(encoding="utf-8"))
    assert guardadas == g.medidas()
    for pdf in ("planilla-de-apoyos.pdf", "prueba-de-lectura.pdf"):
        assert (tmp_path / pdf).read_bytes() == (g.CARPETA / pdf).read_bytes()
