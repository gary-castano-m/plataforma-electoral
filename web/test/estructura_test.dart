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

  testWidgets('desde un líder se agrega un sublíder suyo', (tester) async {
    final backend = BackendFalso();
    await abrir(tester, backend, '/campanas/c1/resultados?lider=marta');
    await tester.tap(find.text('Agregar sublíder'));
    await tester.pumpAndSettle();
    expect(find.text('Nuevo sublíder de Marta'), findsOne);
    await _escribir(tester, 'Pablo', 'Inscribir');
    final pedido = backend.pedidosA('/lideres').singleWhere((p) => p.method == 'POST');
    expect(jsonDecode(pedido.body), {
      'nombre': 'Pablo',
      'liderPadreId': 'marta',
      'cedula': '',
      'celular': '',
      'apodo': '',
      'esOtraPersona': false,
    });
    expect(find.text('Se inscribió a Pablo.'), findsOne);
  });

  testWidgets('desde un grupo, el líder nuevo entra al grupo', (tester) async {
    final backend = BackendFalso();
    await abrir(tester, backend, '/campanas/c1/resultados?grupo=g1');
    await tester.tap(find.text('Agregar líder'));
    await tester.pumpAndSettle();
    await _escribir(tester, 'Pablo', 'Inscribir');
    expect(jsonDecode(backend.pedidosA('/lideres/nuevo/grupo').single.body), {'grupoId': 'g1'});
  });

  testWidgets('si se parece a uno que ya está, pregunta antes de inscribirlo', (tester) async {
    final backend = BackendFalso()..pregunta = 'Puede que ya esté inscrito: Sara (L-0008).';
    await abrir(tester, backend, '/campanas/c1/resultados');
    await tester.tap(find.text('Agregar líder'));
    await tester.pumpAndSettle();
    await _escribir(tester, 'Sara', 'Inscribir');
    expect(find.text('Puede que ya esté inscrito: Sara (L-0008).'), findsOne);

    // Con otro nombre la respuesta ya no vale: hay que preguntar de nuevo.
    await _escribir(tester, 'Sara Prueba', 'Inscribir');
    await tester.tap(find.widgetWithText(FilledButton, 'Es otra persona, inscribirla'));
    await tester.pumpAndSettle();
    final confirmados = [
      for (final p in backend.pedidosA('/lideres').where((p) => p.method == 'POST'))
        (jsonDecode(p.body) as Map<String, dynamic>)['esOtraPersona'],
    ];
    expect(confirmados, [false, false, true]);
    expect(find.text('Se inscribió a Sara Prueba.'), findsOne);
  });

  testWidgets('si el backend lo rechaza, lo escrito no se pierde', (tester) async {
    final backend = BackendFalso()..rechazo = 'El nombre es muy largo.';
    await abrir(tester, backend, '/campanas/c1/resultados');
    await tester.tap(find.text('Agregar líder'));
    await tester.pumpAndSettle();
    await _escribir(tester, 'Sara', 'Inscribir');
    expect(find.text('El nombre es muy largo.'), findsOne);
    expect(find.widgetWithText(TextField, 'Sara'), findsOne);
    expect(find.widgetWithText(FilledButton, 'Inscribir'), findsOne);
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
