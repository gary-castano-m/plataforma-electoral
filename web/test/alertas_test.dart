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

  testWidgets('se anota la cédula de un líder', (tester) async {
    final backend = BackendFalso();
    await abrir(tester, backend, '/campanas/c1/resultados?lider=marta');
    await tester.tap(find.text('Anotar su cédula'));
    await tester.pumpAndSettle();
    await tester.enterText(find.widgetWithText(TextField, 'Cédula'), '1900000201');
    await tester.tap(find.widgetWithText(FilledButton, 'Guardar'));
    await tester.pumpAndSettle();
    expect(jsonDecode(backend.pedidosA('/lideres/marta/cedula').single.body), {'cedula': '1900000201'});
    expect(find.text('Se anotó la cédula de Marta.'), findsOne);
  });
}
