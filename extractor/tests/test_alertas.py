from datetime import date

from extractor.alertas import revisar
from extractor.campanas import crear_campana
from extractor.entregas import POR_LEER, cerrar, recibir

LUNES = date(2026, 12, 21)
UNA, OTRA = "Alcaldía - Eva Gil", "Alcaldía - Leo Paz"


def poner(raiz, campana, lider, *personas):
    crear_campana(raiz, campana, POR_LEER)
    archivo = raiz / POR_LEER / campana / lider / "lista.csv"
    archivo.parent.mkdir(parents=True, exist_ok=True)
    archivo.write_text("Nombre;Cédula\n" + "\n".join(personas), "utf-8")


def cerrar_todo(raiz):
    recibido = recibir(raiz, LUNES)
    for entrega in recibido.entregas:
        cerrar(raiz, entrega)
    return recibido


def test_el_lider_en_dos_campanas_rivales_se_avisa_sin_esperar_la_lectura(tmp_path):
    poner(tmp_path, UNA, "Marta Gómez", "Ana Ruiz;45000501")
    assert cerrar_todo(tmp_path).alerta == ""
    poner(tmp_path, OTRA, "MARTA GOMEZ", "Luz Díaz;45000502")
    alerta = recibir(tmp_path, LUNES).alerta
    assert alerta.startswith("ALERTA ROJA") and "1 líder o sublíder y 0 cédulas" in alerta
    assert "0 registros y 1 entrega sin leer" in (tmp_path / "alertas.html").read_text("utf-8")


def test_quien_dirige_sublideres_tambien_se_detecta(tmp_path):
    poner(tmp_path, UNA, "Marta Gómez/Pedro Ruiz", "Ana Ruiz;45000501")
    poner(tmp_path, OTRA, "Marta Gómez/Sara León", "Luz Díaz;45000502")
    assert "1 líder o sublíder" in cerrar_todo(tmp_path).alerta


def test_la_misma_cedula_con_lideres_distintos(tmp_path):
    poner(tmp_path, UNA, "Marta Gómez", "Ana Ruiz;45000501", "Hugo Cano;45000503")
    poner(tmp_path, OTRA, "Julio Castro", "Ana Ruiz;45000501", "Luz Díaz;45000502")
    cerrar_todo(tmp_path)
    assert "0 líderes o sublíderes y 1 cédula." in revisar(tmp_path)
    pagina = (tmp_path / "alertas.html").read_text("utf-8")
    assert "MARTA GÓMEZ" in pagina and "JULIO CASTRO" in pagina and "45000503" not in pagina
    # El informe puede llegar al candidato: no dice nada del rival, y nada se descuenta.
    for informe in tmp_path.rglob("informe.html"):
        texto = informe.read_text("utf-8")
        assert "ALERTA" not in texto and "cuentan <b>2</b>" in texto


def test_otro_cargo_no_es_la_misma_eleccion(tmp_path):
    poner(tmp_path, UNA, "Marta Gómez", "Ana Ruiz;45000501")
    poner(tmp_path, "Gobernación - Leo Paz", "Marta Gómez", "Ana Ruiz;45000501")
    cerrar_todo(tmp_path)
    assert revisar(tmp_path) == ""
    assert not (tmp_path / "alertas.html").exists()


def test_la_alerta_ve_todos_los_niveles_y_muestra_la_cadena(tmp_path):
    poner(tmp_path, UNA, "Marta Gómez/Pedro Ruiz/Sara León/Iván Toro", "Ana Ruiz;45000501")
    poner(tmp_path, OTRA, "Julio Castro/Eva Mora/Sara León", "Ana Ruiz;45000501")
    assert "1 líder o sublíder" in cerrar_todo(tmp_path).alerta
    revisar(tmp_path)
    pagina = (tmp_path / "alertas.html").read_text("utf-8")
    assert "MARTA GÓMEZ / PEDRO RUIZ / SARA LEÓN / IVÁN TORO" in pagina
    assert "JULIO CASTRO / EVA MORA / SARA LEÓN" in pagina


def test_la_demostracion_no_compite_con_nadie(tmp_path):
    poner(tmp_path, "Demostración", "Marta Gómez", "Ana Ruiz;45000501")
    poner(tmp_path, UNA, "Marta Gómez", "Ana Ruiz;45000501")
    recibido = cerrar_todo(tmp_path)
    assert len(recibido.entregas) == 2 and not recibido.sin_campana
    assert revisar(tmp_path) == ""
