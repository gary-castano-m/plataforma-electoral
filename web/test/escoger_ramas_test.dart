import 'package:flutter/services.dart';
import 'package:flutter_test/flutter_test.dart';
import 'package:material_ui/material_ui.dart';

import 'apoyo_de_pruebas.dart';

void main() {
  setUpAll(prepararIdioma);

  late List<Uri> abiertos;

  Future<void> tocar(WidgetTester tester, Finder que) async {
    await tester.ensureVisible(que);
    await tester.pumpAndSettle();
    await tester.tap(que);
    await tester.pumpAndSettle();
  }

  Future<void> empezar(WidgetTester tester, String ruta, {Size pantalla = const Size(1300, 1400)}) async {
    abiertos = [];
    const canal = MethodChannel('plugins.flutter.io/url_launcher');
    final mensajero = tester.binding.defaultBinaryMessenger;
    mensajero.setMockMethodCallHandler(canal, (pedido) async {
      if (pedido.method == 'launch') abiertos.add(Uri.parse((pedido.arguments as Map)['url'] as String));
      return true;
    });
    addTearDown(() => mensajero.setMockMethodCallHandler(canal, null));
    await abrir(tester, BackendFalso(), ruta, pantalla: pantalla);
    await tocar(tester, find.text('Detallado con filtros'));
  }

  Finder casilla(String nombre) => find.widgetWithText(CheckboxListTile, nombre);
  bool? marca(WidgetTester tester, String nombre) => tester.widget<CheckboxListTile>(casilla(nombre)).value;

  testWidgets('se marca una rama, se quita una de adentro y se dice cuántos van a salir', (tester) async {
    await empezar(tester, '/campanas/c1/resultados');
    expect(find.textContaining('Todavía no sale nadie en detalle'), findsOne);
    expect(tester.widget<FilledButton>(find.widgetWithText(FilledButton, 'Abrir el PDF')).onPressed, isNull);

    await tocar(tester, casilla('Nueva Generación'));
    expect(find.textContaining('De 2 personas: 6 registros uno por uno y 22 por puesto.'), findsOne);
    await tocar(tester, find.byTooltip('Mostrar la gente de Nueva Generación').last);
    await tocar(tester, find.byTooltip('Mostrar la gente de Marta').last);
    await tocar(tester, casilla('Sara'));
    expect(find.textContaining('De 1 persona: 3 registros uno por uno y 10 por puesto.'), findsOne);
    expect(marca(tester, 'Nueva Generación'), isNull);
    expect(marca(tester, 'Toda la campaña'), isNull);
    expect(marca(tester, 'Julio'), isFalse);

    await tocar(tester, find.text('Abrir el PDF'));
    expect(abiertos.single.path, '/api/campanas/c1/reporte/detallado');
    expect(abiertos.single.queryParametersAll, {
      'con': ['g1'],
      'sin': ['sara'],
    });
    expect(find.byType(AlertDialog), findsNothing);
  });

  testWidgets('se puede pedir todo uno por uno o un solo resultado, y marcar todo borra lo que se había quitado', (
    tester,
  ) async {
    await empezar(tester, '/campanas/c1/resultados?lider=marta', pantalla: const Size(360, 740));
    await tocar(tester, find.byTooltip('Ocultar la gente de Marta').last);
    await tocar(tester, find.byTooltip('Mostrar la gente de Marta').last);
    await tocar(tester, casilla('Sara'));
    expect(marca(tester, 'Marta'), isNull);
    await tocar(tester, casilla('Marta'));
    expect(marca(tester, 'Sara'), isTrue);

    await tocar(tester, find.text('Los que no cuentan'));
    await tocar(tester, find.text('Todos').last);
    expect(find.text('De 2 personas: 28 registros uno por uno.'), findsOne);
    await tocar(tester, find.text('Todos'));
    await tocar(tester, find.text('Solo: por revisar').last);
    expect(find.text('De 1 persona: 2 registros uno por uno.'), findsOne);
    await tocar(tester, find.text('Abrir el PDF'));
    expect(abiertos.single.path, '/api/campanas/c1/lideres/marta/reporte/detallado');
    expect(abiertos.single.queryParametersAll, {
      'con': ['marta'],
      'situacion': ['POR_REVISAR'],
    });
  });

  testWidgets('no se ofrece al candidato, ni al presentar', (tester) async {
    await abrir(tester, BackendFalso()..sesion = sesionDe('CLIENTE'), '/campanas/c1/resultados');
    expect(find.text('Detallado con filtros'), findsNothing);

    await abrir(tester, BackendFalso(), '/campanas/c1/resultados');
    expect(find.text('Detallado con filtros'), findsOne);
    await tocar(tester, find.byTooltip('Presentar'));
    await tocar(tester, find.widgetWithText(FilledButton, 'Presentar'));
    expect(find.text('Detallado con filtros'), findsNothing);
  });
}
