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

  test('el aprovechamiento real es lo que sirve de todo lo entregado', () {
    // Marta: 100 entregados y todos consultados. 60 votan en la zona, 25 en otra parte y 15 no están en el censo.
    const marta = Totales(validados: 60, fueraDelTerritorio: 25, fueraDelCenso: 15);
    expect((marta.aprovechamiento, marta.esParcial), (60, false));
    // A medias solo entra lo comprobado.
    const aMedias = Totales(validados: 30, sinValidar: 40, fueraDelTerritorio: 30, porComprobar: 40);
    expect((aMedias.aprovechamiento, aMedias.esParcial, aMedias.faltan), (30, true, 40));
    expect((marta + aMedias).aprovechamiento, 45);
    expect(const Totales(sinValidar: 10, malEscritos: 2, porComprobar: 10).aprovechamiento, isNull);
    expect(const Totales(malEscritos: 2).aprovechamiento, 0);
    expect(const Totales().aprovechamiento, isNull);
  });

  test('un backend que todavía no valida no manda esos totales, y valen cero', () {
    final totales = Totales.deJson({'sinValidar': parte(5)});
    expect((totales.validados, totales.entregados, totales.porComprobar), (0, 5, 5));
  });

  test('cada situación conocida suma o resta, y sale en la cuenta una sola vez', () {
    final enLaCuenta = [...situacionesQueCuentan, ...situacionesQueNoCuentan];
    expect(enLaCuenta, unorderedEquals(Situacion.values.where((s) => s != Situacion.desconocida)));
  });
}
