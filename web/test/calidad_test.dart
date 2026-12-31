import 'dart:convert';

import 'package:flutter_test/flutter_test.dart';
import 'package:material_ui/material_ui.dart';

import 'apoyo_de_pruebas.dart';

const _deMarta = '/campanas/c1/resultados?lider=marta&vista=individual';

BackendFalso _conLugares() => BackendFalso()
  ..medicion = medicionDe(
    puestos: [
      votos('CARTAGENA', 'COLEGIO UNO', 2, cuentan: 2, registros: 4, localidad: 'Histórica'),
      votos('CARTAGENA', 'COLEGIO DOS', 1, localidad: 'De la Virgen', segunLaLista: true),
      votos('TURBACO', 'COLEGIO TRES', 6),
    ],
  );

BackendFalso _conReevaluado() => BackendFalso()
  ..porReevaluar.add({
    'liderId': 'julio',
    'nombre': 'Julio',
    'codigo': 'L-0009',
    'calidad': 52.0,
    'motivo': 'Su calidad es 52 %, por debajo de 70 %.',
  });

void main() {
  setUpAll(prepararIdioma);

  testWidgets('la calidad y el aprovechamiento van aparte, y se ve si mejora entre entregas', (tester) async {
    await abrir(tester, BackendFalso(), _deMarta);
    expect(find.text('90,0 %'), findsOne);
    expect(find.text('33,3 %'), findsOne);
    expect(find.textContaining('Eso no baja la calidad'), findsOne);
    expect(find.text('20 dic 2026: 80,0 %'), findsOne);
    expect(find.text('28 dic 2026: 95,0 %'), findsOne);
  });

  testWidgets('sin consultas no se inventa un porcentaje', (tester) async {
    final backend = BackendFalso();
    backend.medicion['calidad'] = {'porcentaje': null, 'explicacion': 'Falta consultar.'};
    await abrir(tester, backend, _deMarta);
    expect(find.text('Aún no se sabe'), findsOne);
  });

  testWidgets('de un municipio se baja a sus puestos, y tocar uno filtra el listado', (tester) async {
    final backend = _conLugares();
    await abrir(tester, backend, _deMarta, pantalla: const Size(1300, 2200));
    expect(find.text('COLEGIO UNO'), findsNothing);
    // El que más gente tiene va primero.
    expect(
      tester.getTopLeft(find.text('TURBACO (BOLIVAR)')).dy,
      lessThan(tester.getTopLeft(find.text('CARTAGENA (BOLIVAR)')).dy),
    );
    await tester.tap(find.byTooltip('Mostrar lo de CARTAGENA (BOLIVAR)'));
    await tester.pumpAndSettle();
    expect(find.text('1 puesto sale de la lista de puestos, sin confirmar'), findsOne);
    await tester.tap(find.byTooltip('Mostrar lo de Histórica'));
    await tester.pumpAndSettle();
    await tester.tap(find.text('COLEGIO UNO'));
    await tester.pumpAndSettle();

    final parametros = backend.pedidosA('/apoyos').last.url.queryParameters;
    expect(parametros, containsPair('departamento', 'BOLIVAR'));
    expect(parametros, containsPair('municipio', 'CARTAGENA'));
    expect(parametros, containsPair('localidad', 'Histórica'));
    expect(parametros, containsPair('puesto', 'COLEGIO UNO'));
    // Dos personas, pero cuatro registros: dos veces cada una.
    expect(find.text('1 a 1 de 4'), findsOne);
    expect(backend.pedidosA('/calidad'), hasLength(1));

    await tester.tap(find.text('Ver todos'));
    await tester.pumpAndSettle();
    expect(backend.pedidosA('/apoyos').last.url.queryParameters, isNot(contains('municipio')));
  });

  testWidgets('el lugar viaja en la dirección, y un color lo reemplaza', (tester) async {
    final backend = _conLugares();
    await abrir(tester, backend, '$_deMarta&departamento=BOLIVAR&municipio=TURBACO');
    expect(find.text('Votan en TURBACO (BOLIVAR)'), findsOne);
    expect(find.text('1 a 1 de 6'), findsOne);
    await tester.tap(find.textContaining('Duplicado del mismo líder', findRichText: true));
    await tester.pumpAndSettle();
    final parametros = backend.pedidosA('/apoyos').last.url.queryParameters;
    expect(parametros, containsPair('situacion', 'DUPLICADO_PROPIO'));
    expect(parametros, isNot(contains('municipio')));
  });

  testWidgets('si no se puede medir, lo demás sigue y se puede reintentar', (tester) async {
    final backend = BackendFalso()..sinMedicion = true;
    await abrir(tester, backend, _deMarta);
    expect(find.text('1 a 1 de 13'), findsOne);
    backend.sinMedicion = false;
    await tester.tap(find.text('Medir otra vez'));
    await tester.pumpAndSettle();
    expect(find.text('90,0 %'), findsOne);
  });

  testWidgets('desde la campaña se llega a quien está por reevaluar, con su motivo', (tester) async {
    await abrir(tester, _conReevaluado(), '/campanas/c1/resultados');
    await tester.tap(find.text('Julio, calidad 52,0 %'));
    await tester.pumpAndSettle();
    expect(find.textContaining('por debajo de 70 %'), findsOne);
  });

  testWidgets('el aviso no sale en un líder que no lo tiene', (tester) async {
    await abrir(tester, _conReevaluado(), _deMarta);
    // Solo la etiqueta de Julio en la lista de la izquierda.
    expect(find.text('Por reevaluar'), findsOne);
  });

  for (final rol in ['CLIENTE', 'ASISTENTE_DE_CLIENTE']) {
    testWidgets('$rol ve la calidad, pero ni se le pide quién está por reevaluar', (tester) async {
      final backend = _conReevaluado()..sesion = sesionDe(rol);
      await abrir(tester, backend, '/campanas/c1/resultados');
      expect(find.text('90,0 %'), findsOne);
      expect(find.text('Por reevaluar'), findsNothing);
      expect(backend.pedidosA('/por-reevaluar'), isEmpty);
    });
  }

  testWidgets('al presentar desaparece "Por reevaluar", y no se vuelve a pedir', (tester) async {
    final backend = _conReevaluado();
    await abrir(tester, backend, '/campanas/c1/resultados');
    expect(find.text('Por reevaluar'), findsWidgets);
    await tester.tap(find.byTooltip('Presentar'));
    await tester.pumpAndSettle();
    await tester.tap(find.widgetWithText(FilledButton, 'Presentar'));
    await tester.pumpAndSettle();
    final antes = backend.pedidosA('/por-reevaluar').length;
    expect(find.text('Por reevaluar'), findsNothing);
    await tester.tap(find.byTooltip('Actualizar'));
    await tester.pumpAndSettle();
    expect(find.text('Por reevaluar'), findsNothing);
    expect(backend.pedidosA('/por-reevaluar'), hasLength(antes));
  });

  testWidgets('cabe en un celular', (tester) async {
    await abrir(tester, _conLugares(), _deMarta, pantalla: const Size(360, 740));
    expect(find.text('Dónde vota su gente'), findsOne);
  });

  group('asignar un listado a otra campaña', () {
    Map<String, dynamic> documento() => {
      'id': 'd1',
      'liderId': 'marta',
      'entregadoPor': 'Marta',
      'entregadoEl': '2026-12-21',
      'recibidoPor': null,
      'nombre': 'hoja.pdf',
      'tamano': 1000,
      'estado': 'LEIDO',
      'explicacion': 'Leído.',
    };
    BackendFalso backend() => BackendFalso()
      ..documentos.add(documento())
      ..paraAsignar.addAll([
        {'campanaId': 'c2', 'nombre': 'Gobernación', 'estado': 'SE_PUEDE', 'explicacion': null},
        {'campanaId': 'c3', 'nombre': 'Otro edil', 'estado': 'NO_SE_PUEDE', 'explicacion': 'Compite con esta campaña.'},
      ]);
    Future<void> tocarAsignar(WidgetTester tester) async {
      await tester.tap(find.byTooltip('Asignar hoja.pdf a otra campaña'));
      await tester.pumpAndSettle();
    }

    testWidgets('exige confirmar la autorización y dice por qué no se puede en otra', (tester) async {
      final falso = backend();
      await abrir(tester, falso, '/campanas/c1/documentos');
      await tocarAsignar(tester);
      expect(find.text('Compite con esta campaña.'), findsOne);
      final boton = find.widgetWithText(FilledButton, 'Asignar');
      expect(tester.widget<FilledButton>(boton).onPressed, isNull);
      await tester.tap(find.text('Estas personas también autorizaron a ese candidato'));
      await tester.pumpAndSettle();
      await tester.tap(boton);
      await tester.pumpAndSettle();
      expect(jsonDecode(falso.pedidosA('/d1/campanas/c2').single.body), {'autorizado': true, 'esOtraPersona': false});
      expect(find.text('hoja.pdf quedó también en Gobernación.'), findsOne);
    });

    testWidgets('si allá hay alguien parecido, solo sigue cuando dicen que es otra persona', (tester) async {
      final falso = backend()..pregunta = 'Puede que en Gobernación ya estén inscritos: Marta.';
      await abrir(tester, falso, '/campanas/c1/documentos');
      await tocarAsignar(tester);
      await tester.tap(find.text('Estas personas también autorizaron a ese candidato'));
      await tester.pumpAndSettle();
      await tester.tap(find.widgetWithText(FilledButton, 'Asignar'));
      await tester.pumpAndSettle();
      expect(find.textContaining('ya estén inscritos: Marta'), findsOne);
      await tester.tap(find.widgetWithText(FilledButton, 'Son otras personas, asignarlo'));
      await tester.pumpAndSettle();
      expect(jsonDecode(falso.pedidosA('/campanas/c2').last.body), containsPair('esOtraPersona', true));
    });

    testWidgets('no se ofrece al asistente del candidato ni al presentar', (tester) async {
      await abrir(tester, backend()..sesion = sesionDe('ASISTENTE_DE_CLIENTE'), '/campanas/c1/documentos');
      expect(find.byTooltip('Abrir hoja.pdf'), findsOne);
      expect(find.byTooltip('Asignar hoja.pdf a otra campaña'), findsNothing);

      await abrir(tester, backend(), '/campanas/c1/documentos');
      expect(find.byTooltip('Asignar hoja.pdf a otra campaña'), findsOne);
      await tester.tap(find.byTooltip('Presentar'));
      await tester.pumpAndSettle();
      await tester.tap(find.widgetWithText(FilledButton, 'Presentar'));
      await tester.pumpAndSettle();
      expect(find.byTooltip('Asignar hoja.pdf a otra campaña'), findsNothing);
    });
  });
}
