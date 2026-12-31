import 'dart:convert';

import 'package:flutter_test/flutter_test.dart';
import 'package:material_ui/material_ui.dart';

import 'apoyo_de_pruebas.dart';

void main() {
  setUpAll(prepararIdioma);

  testWidgets('la alerta sale completa en la entrada, con las personas en común', (tester) async {
    await abrir(tester, BackendFalso()..alertas.add(alerta()), '/');
    expect(find.text('Un líder está en dos campañas'), findsOne);
    expect(find.text('Marta está en dos campañas de edil.'), findsOne);
    await tester.tap(find.text('Ver 1 persona en común'));
    await tester.pumpAndSettle();
    expect(find.text('Ana Prueba / Ana P.'), findsOne);
  });

  testWidgets('dentro de una campaña solo dice cuántas hay: un candidato puede estar mirando', (tester) async {
    await abrir(tester, BackendFalso()..alertas.add(alerta()), '/campanas/c1/documentos');
    expect(find.textContaining('Luis Paz'), findsNothing);
    expect(find.textContaining('dos campañas'), findsNothing);
    await tester.tap(find.text('1 alerta'));
    await tester.pumpAndSettle();
    expect(find.text('Un líder está en dos campañas'), findsOne);
  });

  testWidgets('al atenderla deja de salir, y la nota es opcional', (tester) async {
    final backend = BackendFalso()..alertas.add(alerta());
    await abrir(tester, backend, '/');
    await tester.tap(find.text('Ya la atendí'));
    await tester.pumpAndSettle();
    await tester.tap(find.text('Marcar como atendida'));
    await tester.pumpAndSettle();
    expect(backend.pedidosA('/api/alertas/marta/m2/atencion'), hasLength(1));
    expect(find.text('Un líder está en dos campañas'), findsNothing);
  });

  testWidgets('una alerta nueva sale sola antes de un minuto', (tester) async {
    final backend = BackendFalso();
    await abrir(tester, backend, '/campanas/c1/resultados');
    expect(find.text('1 alerta'), findsNothing);
    backend.alertas.add(alerta());
    await tester.pump(const Duration(minutes: 1));
    await tester.pumpAndSettle();
    expect(find.text('1 alerta'), findsOne);
  });

  testWidgets('si no se puede revisar, lo dice: no es lo mismo que no haber alertas', (tester) async {
    await abrir(tester, BackendFalso()..sinAlertas = true, '/');
    expect(find.textContaining('No se pudo revisar si hay alertas.'), findsOne);
    expect(find.text('Campaña A'), findsOne);
  });

  testWidgets('se completan los datos de un líder, y se ven los que ya estaban', (tester) async {
    final backend = BackendFalso();
    await abrir(tester, backend, '/campanas/c1/resultados?lider=marta');
    expect(find.textContaining('L-0007'), findsOne);
    await tester.tap(find.text('Sus datos'));
    await tester.pumpAndSettle();
    expect(find.text('3000000001'), findsOne);
    await tester.enterText(find.widgetWithText(TextField, 'Cédula (opcional)'), '1900000201');
    await tester.enterText(find.widgetWithText(TextField, 'Apodo (opcional)'), 'La Mona');
    await tester.tap(find.widgetWithText(FilledButton, 'Guardar'));
    await tester.pumpAndSettle();
    expect(jsonDecode(backend.pedidosA('/lideres/marta/cedula').single.body), {'cedula': '1900000201'});
    expect(jsonDecode(backend.pedidosA('/lideres/marta/contacto').single.body), {
      'celular': '3000000001',
      'apodo': 'La Mona',
    });
    expect(find.text('Se guardaron los datos de Marta.'), findsOne);
  });

  testWidgets('si dos líderes son la misma persona se pregunta en la entrada, y se puede deshacer', (tester) async {
    final backend = BackendFalso()..porAclarar.add(posibleMismo());
    await abrir(tester, backend, '/');
    expect(find.textContaining('son la misma persona?'), findsOne);
    await tester.tap(find.text('Sí, es la misma persona'));
    await tester.pumpAndSettle();
    expect(jsonDecode(backend.pedidosA('/union').single.body), {'unLiderId': 'marta', 'otroLiderId': 'm2'});
    expect(find.textContaining('son la misma persona?'), findsNothing);
    await tester.tap(find.text('Deshacer'));
    await tester.pumpAndSettle();
    expect(jsonDecode(backend.pedidosA('/separacion').single.body), {'liderId': 'm2'});
  });

  testWidgets('decir que son dos personas no las une', (tester) async {
    final backend = BackendFalso()..porAclarar.add(posibleMismo());
    await abrir(tester, backend, '/');
    await tester.tap(find.text('No, son dos personas'));
    await tester.pumpAndSettle();
    expect(backend.pedidosA('/distincion'), hasLength(1));
    expect(backend.pedidosA('/union'), isEmpty);
    expect(find.textContaining('Quedaron como dos personas distintas.'), findsOne);
  });

  testWidgets('muchas preguntas no tapan las campañas', (tester) async {
    final backend = BackendFalso();
    for (final id in ['m2', 'm3', 'm4']) {
      final posible = posibleMismo();
      ((posible['otro'] as Map<String, dynamic>)['lider'] as Map<String, dynamic>)['id'] = id;
      backend.porAclarar.add(posible);
    }
    await abrir(tester, backend, '/');
    expect(find.text('No, son dos personas'), findsNWidgets(2));
    await tester.tap(find.text('Ver las 3 preguntas'));
    await tester.pumpAndSettle();
    expect(find.text('No, son dos personas'), findsNWidgets(3));
  });

  testWidgets('una pareja que ya está en una alerta no se pregunta dos veces', (tester) async {
    final backend = BackendFalso()
      ..porAclarar.add(posibleMismo())
      ..alertas.add(alerta()..['tipo'] = 'POSIBLE_MISMO_LIDER');
    await abrir(tester, backend, '/');
    expect(find.text('Líderes por aclarar'), findsNothing);
    expect(find.text('Sí, es la misma persona'), findsOne);
  });

  testWidgets('dentro de una campaña no se pregunta por líderes de otras', (tester) async {
    final backend = BackendFalso()..porAclarar.add(posibleMismo());
    await abrir(tester, backend, '/campanas/c1/resultados?lider=marta');
    expect(find.textContaining('son la misma persona?'), findsNothing);
    expect(backend.pedidosA('/por-aclarar'), isEmpty);
  });
}
