import 'dart:convert';

import 'package:flutter_test/flutter_test.dart';
import 'package:material_ui/material_ui.dart';

import 'apoyo_de_pruebas.dart';

Finder _campo(String nombre) => find.widgetWithText(TextField, nombre);

Future<void> _tocar(WidgetTester tester, Finder donde) async {
  await tester.ensureVisible(donde);
  await tester.tap(donde);
  await tester.pumpAndSettle();
}

void main() {
  setUpAll(prepararIdioma);

  testWidgets('el cargo sale del nombre de la campaña, y un edil pide hasta la localidad', (tester) async {
    final backend = BackendFalso()..nombreCampana = 'Edil - Eva Gil';
    await abrir(tester, backend, '/campanas/c1/resultados');
    expect(find.textContaining('Falta decir a qué cargo aspira'), findsOne);
    await _tocar(tester, find.text('Decir el cargo y el territorio'));
    await tester.enterText(_campo('Departamento'), 'Bolívar');
    await tester.enterText(_campo('Municipio'), 'Cartagena');
    await tester.pumpAndSettle();
    final guardar = find.widgetWithText(FilledButton, 'Guardar');
    expect(tester.widget<FilledButton>(guardar).onPressed, isNull);
    await tester.enterText(_campo('Localidad'), 'Prueba');
    await tester.pumpAndSettle();
    await _tocar(tester, guardar);
    expect(jsonDecode(backend.pedidosA('/territorio').single.body), {
      'cargo': 'EDIL',
      'departamento': 'Bolívar',
      'municipio': 'Cartagena',
      'localidad': 'Prueba',
    });
    expect(find.text('Edil: Prueba, Cartagena, Bolívar'), findsOne);
  });

  testWidgets('una gobernación solo pide el departamento', (tester) async {
    final backend = BackendFalso()..territorio = {'cargo': 'GOBERNACION', 'departamento': 'Bolívar'};
    await abrir(tester, backend, '/campanas/c1/resultados');
    await _tocar(tester, find.text('Cambiar el territorio'));
    expect(_campo('Municipio'), findsNothing);
    await _tocar(tester, find.widgetWithText(FilledButton, 'Guardar'));
    expect(jsonDecode(backend.pedidosA('/territorio').single.body), {
      'cargo': 'GOBERNACION',
      'departamento': 'Bolívar',
    });
  });

  testWidgets('corregir uno confirmado manda lo escrito, y si no sirve no se pierde', (tester) async {
    final backend = BackendFalso()..rechazo = 'La cédula tiene 9 dígitos.';
    await abrir(tester, backend, '/campanas/c1/resultados');
    await _tocar(tester, find.text('Corregir'));
    await tester.enterText(_campo('Cédula'), '190000010');
    await _tocar(tester, find.widgetWithText(FilledButton, 'Guardar'));
    expect(find.text('La cédula tiene 9 dígitos.'), findsOne);
    expect(find.text('190000010'), findsOne);

    backend.rechazo = null;
    await tester.enterText(_campo('Cédula'), '1900000102');
    await _tocar(tester, find.widgetWithText(FilledButton, 'Guardar'));
    final enviado = jsonDecode(backend.pedidosA('/correccion').last.body) as Map<String, dynamic>;
    expect((enviado['cedula'], enviado['nombre']), ('1900000102', 'Ana Prueba'));
    expect(find.textContaining('Corregido: Ana Prueba'), findsOne);
  });

  testWidgets('si falta la localidad de un puesto, se dice desde el registro', (tester) async {
    final backend = BackendFalso()
      ..censo = {'municipio': 'CARTAGENA', 'puesto': 'COLEGIO DE PRUEBA', 'faltaLocalidad': true};
    await abrir(tester, backend, '/campanas/c1/resultados');
    await _tocar(tester, find.text('Decir la localidad'));
    await tester.enterText(_campo('Localidad'), 'Prueba');
    await tester.pumpAndSettle();
    await _tocar(tester, find.widgetWithText(FilledButton, 'Guardar'));
    expect(jsonDecode(backend.pedidosA('/validacion/puestos').single.body), {
      'municipio': 'CARTAGENA',
      'puesto': 'COLEGIO DE PRUEBA',
      'localidad': 'Prueba',
    });
    expect(find.text('COLEGIO DE PRUEBA quedó en Prueba.'), findsOne);
  });

  testWidgets('en una campaña cerrada no se corrige nada', (tester) async {
    await abrir(tester, BackendFalso()..estadoCampana = 'CERRADA', '/campanas/c1/resultados');
    expect(find.text('Ana Prueba'), findsOne);
    expect(find.text('Corregir'), findsNothing);
  });
}
