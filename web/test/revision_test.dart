import 'dart:convert';

import 'package:flutter_test/flutter_test.dart';
import 'package:material_ui/material_ui.dart';

import 'apoyo_de_pruebas.dart';

void main() {
  setUpAll(prepararIdioma);

  testWidgets('confirmar manda lo corregido y abre el siguiente', (tester) async {
    final backend = BackendFalso();
    await abrir(tester, backend, '/campanas/c1/revision');
    expect(find.text('Faltan 2'), findsOne);
    expect(find.text('Lo que se leyó no tiene forma de cédula'), findsOne);

    await tester.enterText(find.widgetWithText(TextField, 'Cédula'), '1900000601');
    await tester.tap(find.text('Confirmar'));
    await tester.pumpAndSettle();

    final pedido = backend.pedidosA('/p1/confirmacion').single;
    expect(jsonDecode(pedido.body), {
      'cedula': '1900000601',
      'nombre': 'Iván Prueba',
      'celular': '',
      'puestoReportado': '',
    });
    expect(find.text('Confirmado: Iván Prueba. No se repite.'), findsOne);
    expect(find.text('Faltan 1'), findsOne);
    expect(find.widgetWithText(TextField, '1900000602'), findsOne);
  });

  testWidgets('al resolver el último avisa que no queda nada', (tester) async {
    final backend = BackendFalso();
    await abrir(tester, backend, '/campanas/c1/revision');
    for (var i = 0; i < 2; i++) {
      await tester.tap(find.text('Confirmar'));
      await tester.pumpAndSettle();
    }
    expect(find.text('No hay nada por revisar aquí'), findsOne);
  });

  testWidgets('si el backend rechaza la cédula se ve por qué y no se pierde lo escrito', (tester) async {
    final backend = BackendFalso()..rechazo = 'La cédula debe tener de 6 a 8 dígitos, o 10 dígitos si empieza por 1.';
    await abrir(tester, backend, '/campanas/c1/revision');
    await tester.enterText(find.widgetWithText(TextField, 'Cédula'), '123');
    await tester.testTextInput.receiveAction(TextInputAction.done);
    await tester.pumpAndSettle();
    expect(find.text(backend.rechazo!), findsOne);
    expect(tester.widget<TextField>(find.widgetWithText(TextField, 'Cédula')).focusNode!.hasFocus, isTrue);
    expect(find.widgetWithText(TextField, '123'), findsOne);
    expect(find.text('Faltan 2'), findsOne);
  });

  testWidgets('descartar pide el motivo, y cancelar no hace nada', (tester) async {
    final backend = BackendFalso();
    await abrir(tester, backend, '/campanas/c1/revision');
    await tester.tap(find.text('Descartar'));
    await tester.pumpAndSettle();
    await tester.tap(find.text('Cancelar'));
    await tester.pumpAndSettle();
    expect(backend.pedidosA('/descarte'), isEmpty);

    await tester.tap(find.text('Descartar'));
    await tester.pumpAndSettle();
    final descartar = find.widgetWithText(FilledButton, 'Descartar');
    expect(tester.widget<FilledButton>(descartar).onPressed, isNull);
    await tester.enterText(find.widgetWithText(TextField, 'Motivo'), 'Está tachado');
    await tester.pumpAndSettle();
    await tester.tap(descartar);
    await tester.pumpAndSettle();
    expect(jsonDecode(backend.pedidosA('/p1/descarte').single.body), {'motivo': 'Está tachado'});
  });

  testWidgets('en una campaña cerrada se mira, pero no se cambia', (tester) async {
    await abrir(tester, BackendFalso()..estadoCampana = 'CERRADA', '/campanas/c1/revision');
    expect(find.textContaining('no recibe cambios'), findsOne);
    expect(tester.widget<FilledButton>(find.widgetWithText(FilledButton, 'Confirmar')).onPressed, isNull);
  });

  testWidgets('cabe en un celular', (tester) async {
    await abrir(tester, BackendFalso(), '/campanas/c1/revision?lider=sara', pantalla: const Size(360, 740));
    await tester.tap(find.byTooltip('Siguiente'));
    await tester.pumpAndSettle();
    expect(find.widgetWithText(TextField, '1900000602'), findsOne);
  });
}
