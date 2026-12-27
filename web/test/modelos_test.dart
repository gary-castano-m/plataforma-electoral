import 'package:flutter_test/flutter_test.dart';
import 'package:plataforma_web/comun/formatos.dart';
import 'package:plataforma_web/datos/modelos.dart';
import 'package:plataforma_web/resultados/seleccion.dart';

import 'apoyo_de_pruebas.dart';

void main() {
  setUpAll(prepararIdioma);

  test('lo entregado menos cada resta da lo que cuenta', () {
    const t = Totales(sinValidar: 189, repetidosPrimero: 6, duplicados: 30);
    expect(t.entregados, 225);
    expect(t.cuentan, 195);
    expect(t.entregados - t.repetidosDespues - t.duplicados - t.porRevisar - t.descartados, t.cuentan);
    expect(porcentaje(t.porcentaje(t.cuentan)), '86,7 %');
  });

  test('sin registros el porcentaje es cero, no un error', () {
    expect(const Totales().porcentaje(0), 0);
  });

  test('entiende un backend que todavía no informa los duplicados', () {
    final json = totales(sinValidar: 4)..remove('duplicados');
    expect(Totales.deJson(json).entregados, 4);
  });

  test('una situación nueva del backend no tumba la web', () {
    expect(Situacion.deCodigo('ALGO_NUEVO'), Situacion.desconocida);
  });

  test('cuelga a cada sublíder de quien tiene encima, sin importar el nivel', () {
    Map<String, dynamic> resumen(String id, String? padre) => {
      'liderId': id,
      'nombre': id,
      'liderPadreId': padre,
      'propio': totales(sinValidar: 1),
      'conSublideres': totales(sinValidar: 1),
    };
    final e = Estructura.armar(
      lideres: [
        {'id': 'marta', 'grupoId': 'g'},
      ],
      // Luis llega antes que quienes tiene encima: el orden no debe importar.
      resumenLideres: [resumen('luis', 'sara'), resumen('sara', 'marta'), resumen('marta', null)],
      resumenGrupos: [
        {'grupoId': 'g', 'nombre': 'Grupo', 'sublideres': 2, 'totales': totales(sinValidar: 3)},
      ],
    );
    expect(e.encimaDe(e.porId['luis']!).map((l) => l.nombre), ['marta', 'sara']);
    expect(e.porId['marta']!.personasDebajo, 2);
    expect(e.grupos.single.lideres.single.nombre, 'marta');
    expect(e.lideresSinGrupo, isEmpty);
    expect(e.totales.cuentan, 3);
  });

  test('escribe la cédula con puntos', () {
    expect(cedulaConPuntos('1900000101'), '1.900.000.101');
    expect(cedulaConPuntos('900101'), '900.101');
  });

  test('lo elegido va y vuelve por la dirección de la página', () {
    for (final s in const [
      Seleccion.campana(),
      Seleccion.grupo('g1'),
      Seleccion.lider('m'),
      Seleccion.lider('m', vista: Vista.individual),
    ]) {
      expect(Seleccion.deParametros(Uri.parse(s.ruta('c1', 'resultados')).queryParameters), s);
    }
  });
}
