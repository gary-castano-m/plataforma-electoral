import 'package:flutter_test/flutter_test.dart';
import 'package:go_router/go_router.dart';
import 'package:material_ui/material_ui.dart';

import 'apoyo_de_pruebas.dart';

Future<void> _responder(WidgetTester tester, String boton, String accion) async {
  await tester.tap(find.byTooltip(boton));
  await tester.pumpAndSettle();
  await tester.tap(find.widgetWithText(FilledButton, accion));
  await tester.pumpAndSettle();
}

void main() {
  setUpAll(prepararIdioma);

  testWidgets('al presentar no se ven alertas ni otras campañas, y todo vuelve al terminar', (tester) async {
    await abrir(tester, BackendFalso()..alertas.add(alerta()), '/campanas/c1/resultados');
    expect(find.text('1 alerta'), findsOne);
    await _responder(tester, 'Presentar', 'Presentar');
    expect(find.text('1 alerta'), findsNothing);
    expect(find.byTooltip('Cambiar de campaña'), findsNothing);
    expect(find.text('Agregar líder'), findsNothing);
    expect(find.text('Toda la campaña'), findsWidgets);
    expect(find.text('Reporte en PDF'), findsOne);

    await _responder(tester, 'Terminar la presentación', 'Terminar');
    expect(find.text('1 alerta'), findsOne);
    expect(find.byTooltip('Cambiar de campaña'), findsOne);
  });

  testWidgets('al presentar no se ofrece el detalle con cédulas de un líder', (tester) async {
    await abrir(tester, BackendFalso(), '/campanas/c1/resultados?lider=marta');
    expect(find.text('Detallado solo de lo suyo'), findsOne);
    await _responder(tester, 'Presentar', 'Presentar');
    expect(find.text('Detallado solo de lo suyo'), findsNothing);
    expect(find.text('Reporte en PDF'), findsOne);
  });

  testWidgets('al presentar no se llega a la entrada ni a otra campaña, pero sí a las secciones', (tester) async {
    await abrir(tester, BackendFalso()..alertas.add(alerta()), '/campanas/c1/resultados');
    await _responder(tester, 'Presentar', 'Presentar');
    for (final ruta in ['/', '/campanas/c2/resultados', '/campanas/c10/resultados', '/no-existe']) {
      GoRouter.of(tester.element(find.byTooltip('Actualizar'))).go(ruta);
      await tester.pumpAndSettle();
      expect(find.text('Elige una campaña'), findsNothing, reason: ruta);
      expect(find.text('Campaña A'), findsOne, reason: ruta);
    }
    await tester.tap(find.text('Documentos'));
    await tester.pumpAndSettle();
    expect(find.text('Subir documentos'), findsOne);
  });
}
