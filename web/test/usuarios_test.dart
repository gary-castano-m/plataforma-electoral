import 'dart:convert';

import 'package:flutter_test/flutter_test.dart';
import 'package:material_ui/material_ui.dart';

import 'apoyo_de_pruebas.dart';

Future<void> _menu(WidgetTester tester, String cual, String opcion) async {
  await tester.tap(find.byTooltip(cual));
  await tester.pumpAndSettle();
  await tester.tap(find.text(opcion).last);
  await tester.pumpAndSettle();
}

Future<void> _escribir(WidgetTester tester, String campo, String texto) async {
  await tester.enterText(find.widgetWithText(TextField, campo), texto);
  await tester.pump();
}

void main() {
  setUpAll(prepararIdioma);

  testWidgets('sin haber entrado no se ve nada, y después de entrar se llega a donde se iba', (tester) async {
    final backend = BackendFalso()..sesion = null;
    await abrir(tester, backend, '/campanas/c1/documentos');
    expect(find.text('Entrar'), findsOne);
    expect(backend.pedidosA('/campanas'), isEmpty);

    await _escribir(tester, 'Usuario', 'gary');
    await _escribir(tester, 'Contraseña', 'no es');
    await tester.tap(find.text('Entrar'));
    await tester.pumpAndSettle();
    expect(find.textContaining('no son correctos'), findsOne);

    await _escribir(tester, 'Contraseña', backend.clave);
    await tester.tap(find.text('Entrar'));
    await tester.pumpAndSettle();
    expect(find.text('Subir documentos'), findsOne);
  });

  testWidgets('con la contraseña temporal solo se puede escoger la propia', (tester) async {
    final backend = BackendFalso()..sesion = sesionDe('CLIENTE', debeCambiarClave: true);
    await abrir(tester, backend, '/campanas/c1/resultados');
    expect(find.text('Escoge tu contraseña'), findsOne);

    await _escribir(tester, 'La temporal que te dieron', 'k7mp-x3qd-9hta');
    await _escribir(tester, 'La nueva', 'cinco iguanas en el patio');
    await _escribir(tester, 'La nueva, otra vez', 'cinco iguanas x');
    expect(find.text('No es igual a la nueva'), findsOne);
    expect(tester.widget<FilledButton>(find.widgetWithText(FilledButton, 'Guardar')).onPressed, isNull);
    await _escribir(tester, 'La nueva, otra vez', 'cinco iguanas en el patio');
    await tester.tap(find.text('Guardar'));
    await tester.pumpAndSettle();

    // Un candidato no elige campaña: llega a la suya.
    expect(backend.clave, 'cinco iguanas en el patio');
    expect(find.text('Toda la campaña'), findsWidgets);
  });

  testWidgets('el candidato mira los resultados y nada más', (tester) async {
    final backend = BackendFalso()
      ..sesion = sesionDe('CLIENTE')
      ..alertas.add(alerta())
      ..porAclarar.add(posibleMismo());
    await abrir(tester, backend, '/');
    expect(find.text('Toda la campaña'), findsWidgets);
    for (final escondido in [
      'Por revisar (2)',
      'Documentos',
      'Agregar líder',
      'Corregir',
      '1 alerta',
      'Revisar 2 pendientes',
    ]) {
      expect(find.text(escondido), findsNothing, reason: escondido);
    }
    expect(find.byTooltip('Cambiar de campaña'), findsNothing);
    expect(find.byTooltip('Presentar'), findsNothing);
    // Tampoco las pide: el backend se las negaría y saldría un error.
    expect(backend.pedidos.where((p) => RegExp('alertas|identidades|usuarios').hasMatch(p.url.path)), isEmpty);

    for (final cerrada in ['/campanas/c1/revision', '/campanas/c1/documentos', '/usuarios']) {
      await abrir(tester, backend, cerrada);
      expect(find.text('Registros entregados'), findsOne, reason: cerrada);
    }
  });

  testWidgets('el asistente del candidato recibe listados, pero no retira ni revisa', (tester) async {
    final backend = BackendFalso()
      ..sesion = sesionDe('ASISTENTE_DE_CLIENTE')
      ..documentos.add({
        'id': 'd0',
        'liderId': 'julio',
        'entregadoPor': 'Julio',
        'entregadoEl': '2026-12-21',
        'nombre': 'lunes.pdf',
        'tamano': 10,
        'estado': 'POR_LEER',
        'explicacion': 'Falta leer.',
      });
    await abrir(tester, backend, '/campanas/c1/documentos?lider=julio');
    expect(find.text('Subir documentos'), findsOne);
    expect(find.byTooltip('Abrir lunes.pdf'), findsOne);
    expect(find.byTooltip('Retirar lunes.pdf'), findsNothing);
    expect(find.text('Quién lo recibe (opcional)'), findsNothing);
    expect(find.text('Completar'), findsNothing);
    expect(find.textContaining('Por revisar'), findsNothing);
  });

  testWidgets('el asistente administrativo trabaja en sus campañas, sin alertas ni fichas', (tester) async {
    final backend = BackendFalso()
      ..sesion = sesionDe('ASISTENTE')
      ..alertas.add(alerta());
    await abrir(tester, backend, '/');
    expect(find.text('Elige una campaña'), findsOne);
    expect(find.text('Nueva campaña'), findsNothing);
    expect(find.text('Usuarios'), findsNothing);
    await tester.tap(find.text('Campaña A'));
    await tester.pumpAndSettle();
    expect(find.text('Por revisar (2)'), findsOne);
    expect(find.text('Agregar líder'), findsOne);
    expect(find.text('Corregir'), findsOne);
    expect(find.text('Completar la ficha del candidato'), findsNothing);
    expect(backend.pedidosA('/alertas'), isEmpty);
  });

  testWidgets('si la sesión se vence, pide entrar y vuelve a donde estaba', (tester) async {
    final backend = BackendFalso();
    await abrir(tester, backend, '/campanas/c1/documentos');
    backend.sesion = null;
    await tester.tap(find.byTooltip('Actualizar'));
    await tester.pumpAndSettle();
    expect(find.text('Entrar'), findsOne);

    await _escribir(tester, 'Usuario', 'gary');
    await _escribir(tester, 'Contraseña', backend.clave);
    await tester.testTextInput.receiveAction(TextInputAction.done);
    await tester.pumpAndSettle();
    expect(find.text('Subir documentos'), findsOne);
  });

  testWidgets('si no hay conexión al salir, lo dice en lugar de fingir que salió', (tester) async {
    final backend = BackendFalso();
    await abrir(tester, backend, '/campanas/c1/resultados');
    backend.apagado = true;
    await _menu(tester, 'Tu cuenta', 'Salir');
    expect(find.textContaining('No se cerró la sesión'), findsOne);
    backend.apagado = false;
    await _menu(tester, 'Tu cuenta', 'Salir');
    expect(find.text('Entrar'), findsOne);
  });

  testWidgets('al abrir sin conexión se puede reintentar', (tester) async {
    final backend = BackendFalso()..apagado = true;
    await abrir(tester, backend, '/');
    expect(find.text('No se pudo cargar'), findsOne);
    backend.apagado = false;
    await tester.tap(find.text('Intentar otra vez'));
    await tester.pumpAndSettle();
    expect(find.text('Elige una campaña'), findsOne);
  });

  testWidgets('crear al asistente de un candidato: pide su campaña y muestra la contraseña una vez', (tester) async {
    final backend = BackendFalso();
    await abrir(tester, backend, '/usuarios');
    await tester.tap(find.text('Nuevo usuario'));
    await tester.pumpAndSettle();
    await _escribir(tester, 'Nombre', 'Marta Pérez');
    await _escribir(tester, 'Usuario, con el que va a entrar', 'marta.perez');
    await tester.tap(find.text('Tipo de usuario').first);
    await tester.pumpAndSettle();
    await tester.tap(find.text('Asistente del candidato').last);
    await tester.pumpAndSettle();
    expect(find.text('Sube listados e inscribe líderes en su campaña. No borra ni valida.'), findsOne);
    expect(tester.widget<FilledButton>(find.widgetWithText(FilledButton, 'Crear')).onPressed, isNull);
    await tester.tap(find.text('Su campaña').first);
    await tester.pumpAndSettle();
    await tester.tap(find.text('Campaña A').last);
    await tester.pumpAndSettle();
    await tester.tap(find.text('Crear'));
    await tester.pumpAndSettle();

    final enviado = jsonDecode(backend.pedidos.lastWhere((p) => p.method == 'POST').body) as Map<String, dynamic>;
    expect(enviado, {
      'usuario': 'marta.perez',
      'nombre': 'Marta Pérez',
      'rol': 'ASISTENTE_DE_CLIENTE',
      'campanas': ['c1'],
    });
    expect(find.textContaining('k7mp-x3qd-9hta'), findsOne);
    await tester.tap(find.text('Listo'));
    await tester.pumpAndSettle();
    expect(find.textContaining('k7mp-x3qd-9hta'), findsNothing);
    expect(find.text('Asistente del candidato. Campaña A'), findsOne);
  });

  testWidgets('desactivar pregunta antes, y se puede ver qué hizo cada uno', (tester) async {
    final backend = BackendFalso()..usuarios.add(usuario('u2', 'ana', 'Ana', 'ASISTENTE'));
    await abrir(tester, backend, '/usuarios');
    expect(find.text('Asistente administrativo. Todavía sin campañas: no ve nada'), findsOne);
    await _menu(tester, 'Opciones de Ana', 'Ver qué ha hecho');
    expect(find.text('Subió un documento'), findsOne);
    await tester.tap(find.text('Cerrar'));
    await tester.pumpAndSettle();

    await _menu(tester, 'Opciones de Ana', 'Desactivar');
    await tester.tap(find.widgetWithText(FilledButton, 'Desactivar'));
    await tester.pumpAndSettle();
    expect(find.text('Desactivado'), findsOne);

    await tester.tap(find.byTooltip('Opciones de Gary'));
    await tester.pumpAndSettle();
    expect(find.text('Desactivar'), findsNothing);
  });
}
