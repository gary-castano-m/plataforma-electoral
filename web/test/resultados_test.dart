import 'package:flutter/services.dart';
import 'package:flutter_test/flutter_test.dart';
import 'package:material_ui/material_ui.dart';
import 'package:plataforma_web/datos/modelos.dart';
import 'package:plataforma_web/resultados/arbol.dart';

import 'apoyo_de_pruebas.dart';

void main() {
  setUpAll(prepararIdioma);

  testWidgets('de la lista de campañas se llega a los resultados', (tester) async {
    await abrir(tester, BackendFalso(), '/');
    await tester.tap(find.text('Campaña A'));
    await tester.pumpAndSettle();
    // 20 + 2 del grupo y 5 de Julio, de 35 entregados.
    expect(find.textContaining('De 35 entregados'), findsOne);
  });

  testWidgets('en Individual solo se ve lo propio y en Grupal también su gente', (tester) async {
    final backend = BackendFalso();
    await abrir(tester, backend, '/campanas/c1/resultados?lider=marta');
    expect(find.textContaining('De 27 entregados'), findsOne);
    expect(backend.pedidosA('/apoyos').last.url.queryParameters, containsPair('conSublideres', 'true'));

    await tester.tap(find.text('Individual'));
    await tester.pumpAndSettle();
    expect(find.textContaining('De 13 entregados'), findsOne);
    final parametros = backend.pedidosA('/apoyos').last.url.queryParameters;
    expect(parametros, containsPair('liderId', 'marta'));
    expect(parametros, isNot(contains('conSublideres')));
  });

  testWidgets('cada resta se ve con su cantidad y cada repetido con su explicación', (tester) async {
    await abrir(tester, BackendFalso(), '/campanas/c1/resultados?lider=marta&vista=individual');
    expect(find.text('−3'), findsOne);
    // Lo que está en cero no sale.
    expect(find.textContaining('Repetido, llegó después', findRichText: true), findsNothing);
    expect(find.textContaining('Descartado.', findRichText: true), findsNothing);
    expect(find.text('1.900.000.101'), findsOne);
    expect(find.text('Repetida: después también la entregó Julio. Cuenta aquí.'), findsOne);
  });

  testWidgets('en la lista, el porcentaje y la cantidad salen de los mismos números', (tester) async {
    Map<String, dynamic> parte(int cantidad) => {'cantidad': cantidad, 'porcentaje': 0};
    final totales = {
      'validados': parte(15),
      'sinValidar': parte(20),
      'fueraDelTerritorio': parte(5),
      'porComprobar': parte(20),
    };
    await tester.pumpWidget(
      MaterialApp(
        home: Scaffold(
          body: Arbol(
            estructura: Estructura.armar(
              lideres: [
                {'id': 'nora', 'nombre': 'Nora', 'codigo': 'L-0003'},
              ],
              resumenLideres: [
                {'liderId': 'nora', 'nombre': 'Nora', 'propio': totales, 'conSublideres': totales},
              ],
              resumenGrupos: const [],
            ),
            seleccion: null,
            alElegir: (_) {},
          ),
        ),
      ),
    );
    // Nora y toda la campaña, que es solo ella.
    expect(find.text('37,5 %'), findsNWidgets(2));
    expect(find.text('15 de 40'), findsNWidgets(2));
    expect(find.text('Faltan 20 por comprobar'), findsNWidgets(2));
  });

  testWidgets('dice cuáles hojas venían repetidas y de dónde salió cada registro', (tester) async {
    await abrir(tester, BackendFalso(), '/campanas/c1/resultados?lider=marta&vista=individual');
    expect(find.textContaining('martes.pdf, hoja 4'), findsOne);
    expect(find.text('1: Venía suelto en otra hoja.'), findsOne);
    expect(find.text('Marta: el archivo copia.pdf es idéntico al del 21/12/2026.'), findsOne);
    expect(find.text('21 dic 2026 (lunes.pdf, hoja 2, renglón 5)'), findsOne);
  });

  testWidgets('si falla la explicación, los totales siguen a la vista y se puede reintentar', (tester) async {
    final backend = BackendFalso()..sinExplicacion = true;
    await abrir(tester, backend, '/campanas/c1/resultados?lider=marta&vista=individual');
    expect(find.textContaining('De 13 entregados'), findsOne);
    backend.sinExplicacion = false;
    await tester.tap(find.text('Intentar otra vez'));
    await tester.pumpAndSettle();
    expect(find.textContaining('martes.pdf, hoja 4'), findsOne);
  });

  testWidgets('al tocar un color se ven solo esos registros, y se puede volver a todos', (tester) async {
    final backend = BackendFalso();
    await abrir(tester, backend, '/campanas/c1/resultados?lider=marta&vista=individual');
    expect(find.text('1 a 1 de 13'), findsOne);

    await tester.tap(find.textContaining('Duplicado del mismo líder', findRichText: true));
    await tester.pumpAndSettle();
    expect(backend.pedidosA('/apoyos').last.url.queryParameters, containsPair('situacion', 'DUPLICADO_PROPIO'));
    expect(find.text('1 a 1 de 3'), findsOne);
    // Los motivos no cambian al filtrar: no se vuelven a pedir.
    expect(backend.pedidosA('/explicacion'), hasLength(1));

    await tester.tap(find.text('Ver todos'));
    await tester.pumpAndSettle();
    expect(backend.pedidosA('/apoyos').last.url.queryParameters, isNot(contains('situacion')));
    expect(find.text('1 a 1 de 13'), findsOne);
  });

  testWidgets('el árbol abre a los sublíderes y deja elegir un grupo', (tester) async {
    final backend = BackendFalso();
    await abrir(tester, backend, '/campanas/c1/resultados');
    expect(find.text('Sara'), findsNothing);
    await tester.tap(find.byTooltip('Mostrar la gente de Marta'));
    await tester.pumpAndSettle();
    expect(find.text('Sara'), findsOne);

    await tester.tap(find.text('Nueva Generación'));
    await tester.pumpAndSettle();
    expect(find.text('Grupo con 1 líder y 1 sublíder'), findsOne);
    expect(backend.pedidosA('/apoyos').last.url.queryParameters, containsPair('grupoId', 'g1'));
  });

  testWidgets('el reporte en PDF se pide de lo que está elegido, también desde un celular', (tester) async {
    final abiertos = <String>[];
    const canal = MethodChannel('plugins.flutter.io/url_launcher');
    tester.binding.defaultBinaryMessenger.setMockMethodCallHandler(canal, (pedido) async {
      if (pedido.method == 'launch') abiertos.add((pedido.arguments as Map)['url'] as String);
      return true;
    });
    addTearDown(() => tester.binding.defaultBinaryMessenger.setMockMethodCallHandler(canal, null));
    final backend = BackendFalso()..sesion = sesionDe('CLIENTE');
    for (final (ruta, filtro) in [
      ('', ''),
      ('?lider=marta&vista=individual', '?liderId=marta'),
      ('?lider=marta', '?liderId=marta&conSublideres=true'),
      ('?grupo=g1', '?grupoId=g1'),
    ]) {
      await abrir(tester, backend, '/campanas/c1/resultados$ruta', pantalla: const Size(360, 740));
      expect(find.text('Detallado solo de lo suyo'), findsNothing, reason: ruta);
      await tester.tap(find.text('Reporte en PDF'));
      await tester.pumpAndSettle();
      expect(abiertos.last, endsWith('/api/campanas/c1/reporte$filtro'), reason: ruta);
    }

    // El detalle lleva nombres y cédulas: solo para quien procesa, y de un líder a la vez.
    backend.sesion = sesionDe('ASISTENTE');
    await abrir(tester, backend, '/campanas/c1/resultados', pantalla: const Size(360, 740));
    expect(find.text('Detallado solo de lo suyo'), findsNothing);
    await abrir(tester, backend, '/campanas/c1/resultados?lider=marta', pantalla: const Size(360, 740));
    await tester.ensureVisible(find.text('Detallado solo de lo suyo'));
    await tester.tap(find.text('Detallado solo de lo suyo'));
    await tester.pumpAndSettle();
    expect(abiertos.last, endsWith('/api/campanas/c1/lideres/marta/reporte'));
  });

  testWidgets('en un celular nada se sale de la pantalla y se puede cambiar de líder', (tester) async {
    await abrir(tester, BackendFalso(), '/campanas/c1/resultados?lider=marta', pantalla: const Size(360, 740));
    await tester.tap(find.text('Elegir grupo o líder'));
    await tester.pumpAndSettle();
    await tester.tap(find.text('Julio'));
    await tester.pumpAndSettle();
    expect(find.textContaining('De 7 entregados'), findsOne);
  });

  testWidgets('si el backend está apagado lo dice, y se puede reintentar', (tester) async {
    final backend = BackendFalso()..apagado = true;
    await abrir(tester, backend, '/campanas/c1/resultados');
    expect(find.textContaining('No se pudo conectar con el backend'), findsOne);
    backend.apagado = false;
    await tester.tap(find.text('Intentar otra vez'));
    await tester.pumpAndSettle();
    expect(find.text('Registros entregados'), findsOne);
  });

  testWidgets('un líder que no existe lleva de vuelta a la campaña', (tester) async {
    await abrir(tester, BackendFalso(), '/campanas/c1/resultados?lider=nadie');
    await tester.tap(find.widgetWithText(FilledButton, 'Ver toda la campaña'));
    await tester.pumpAndSettle();
    expect(find.text('Registros entregados'), findsOne);
  });
}
