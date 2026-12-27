import 'dart:convert';

import 'package:flutter_test/flutter_test.dart';
import 'package:material_ui/material_ui.dart';

import 'apoyo_de_pruebas.dart';

Future<void> _escribir(WidgetTester tester, String nombre, String accion) async {
  await tester.enterText(find.widgetWithText(TextField, 'Nombre'), nombre);
  await tester.pumpAndSettle();
  await tester.tap(find.widgetWithText(FilledButton, accion));
  await tester.pumpAndSettle();
}

void main() {
  setUpAll(prepararIdioma);

  testWidgets('crear una campaña lleva a ella', (tester) async {
    final backend = BackendFalso();
    await abrir(tester, backend, '/');
    await tester.tap(find.text('Nueva campaña'));
    await tester.pumpAndSettle();
    await _escribir(tester, 'Campaña A', 'Crear');
    expect(jsonDecode(backend.pedidos.firstWhere((p) => p.method == 'POST').body), {'nombre': 'Campaña A'});
    expect(find.text('Toda la campaña'), findsWidgets);
  });

  testWidgets('desde un líder se agrega un sublíder suyo', (tester) async {
    final backend = BackendFalso();
    await abrir(tester, backend, '/campanas/c1/resultados?lider=marta');
    await tester.tap(find.text('Agregar sublíder'));
    await tester.pumpAndSettle();
    expect(find.text('Nuevo sublíder de Marta'), findsOne);
    await _escribir(tester, 'Pablo', 'Agregar');
    final pedido = backend.pedidosA('/lideres').singleWhere((p) => p.method == 'POST');
    expect(jsonDecode(pedido.body), {'nombre': 'Pablo', 'liderPadreId': 'marta'});
    expect(find.text('Se agregó a Pablo.'), findsOne);
  });

  testWidgets('desde un grupo, el líder nuevo entra al grupo', (tester) async {
    final backend = BackendFalso();
    await abrir(tester, backend, '/campanas/c1/resultados?grupo=g1');
    await tester.tap(find.text('Agregar líder'));
    await tester.pumpAndSettle();
    await _escribir(tester, 'Pablo', 'Agregar');
    expect(jsonDecode(backend.pedidosA('/lideres/nuevo/grupo').single.body), {'grupoId': 'g1'});
  });

  testWidgets('avisa si ya hay alguien con ese nombre, y si el backend lo rechaza no se pierde', (tester) async {
    final backend = BackendFalso()..rechazo = 'El nombre es muy largo.';
    await abrir(tester, backend, '/campanas/c1/resultados');
    await tester.tap(find.text('Agregar líder'));
    await tester.pumpAndSettle();
    await tester.enterText(find.widgetWithText(TextField, 'Nombre'), ' sara ');
    await tester.pumpAndSettle();
    expect(find.textContaining('sublíder de Marta'), findsOne);
    await tester.tap(find.widgetWithText(FilledButton, 'Agregar'));
    await tester.pumpAndSettle();
    expect(find.text('El nombre es muy largo.'), findsOne);
    expect(find.text(' sara '), findsOne);
  });

  testWidgets('a un líder se le puede quitar el grupo; un sublíder no lo elige', (tester) async {
    final backend = BackendFalso();
    await abrir(tester, backend, '/campanas/c1/resultados?lider=marta');
    await tester.tap(find.text('Cambiar de grupo'));
    await tester.pumpAndSettle();
    await tester.tap(find.widgetWithText(ListTile, 'Sin grupo'));
    await tester.pumpAndSettle();
    expect(backend.pedidosA('/lideres/marta/grupo').single.method, 'DELETE');

    await abrir(tester, backend, '/campanas/c1/resultados?lider=sara');
    expect(find.text('Cambiar de grupo'), findsNothing);
  });

  testWidgets('en una campaña cerrada no se agrega nada', (tester) async {
    await abrir(tester, BackendFalso()..estadoCampana = 'CERRADA', '/campanas/c1/resultados');
    expect(find.text('Agregar líder'), findsNothing);
  });
}
