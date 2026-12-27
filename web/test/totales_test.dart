import 'package:flutter_test/flutter_test.dart';
import 'package:plataforma_web/comun/situaciones.dart';
import 'package:plataforma_web/datos/modelos.dart';

void main() {
  Map<String, dynamic> parte(int cantidad) => {'cantidad': cantidad, 'porcentaje': 0};

  test('lo validado cuenta; lo que está fuera del censo o del territorio se entregó pero no cuenta', () {
    final totales = Totales.deJson({
      'validados': parte(10),
      'sinValidar': parte(5),
      'fueraDelCenso': parte(2),
      'fueraDelTerritorio': parte(3),
    });
    expect(totales.cuentan, 15);
    expect(totales.entregados, 20);
    expect((totales + totales).entregados, 40);
  });

  test('un backend que todavía no valida no manda esos totales, y valen cero', () {
    final totales = Totales.deJson({'sinValidar': parte(5)});
    expect((totales.validados, totales.entregados), (0, 5));
  });

  test('cada situación conocida suma o resta, y sale en la cuenta una sola vez', () {
    final enLaCuenta = [...situacionesQueCuentan, ...situacionesQueNoCuentan];
    expect(enLaCuenta, unorderedEquals(Situacion.values.where((s) => s != Situacion.desconocida)));
  });
}
