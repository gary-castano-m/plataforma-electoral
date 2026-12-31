import 'dart:convert';
import 'dart:typed_data';

import 'package:file_selector_platform_interface/file_selector_platform_interface.dart';
import 'package:flutter_test/flutter_test.dart';
import 'package:material_ui/material_ui.dart';

import 'apoyo_de_pruebas.dart';

/// Responde como si la persona hubiera elegido estos archivos en la ventana del sistema.
class SelectorFalso extends FileSelectorPlatform {
  SelectorFalso(this.archivos);

  final List<XFile> archivos;

  @override
  Future<List<XFile>> openFiles({
    List<XTypeGroup>? acceptedTypeGroups,
    String? initialDirectory,
    String? confirmButtonText,
  }) async => archivos;
}

XFile archivo(String nombre, [String contenido = '%PDF-inventado']) {
  final bytes = Uint8List.fromList(utf8.encode(contenido));
  return XFile.fromData(bytes, path: nombre, name: nombre, length: bytes.length);
}

Future<void> elegir(WidgetTester tester, List<XFile> archivos) async {
  FileSelectorPlatform.instance = SelectorFalso(archivos);
  await tester.ensureVisible(find.text('Elegir archivos'));
  await tester.tap(find.text('Elegir archivos'));
  await tester.pumpAndSettle();
}

Future<void> buscar(WidgetTester tester, String campo, String texto) async {
  await tester.enterText(find.widgetWithText(TextField, campo), texto);
  await tester.pumpAndSettle();
  await tester.tap(find.widgetWithText(FilledButton, 'Buscar'));
  await tester.pumpAndSettle();
}

VoidCallback? botonDeSubir(WidgetTester tester) =>
    tester.widget<FilledButton>(find.widgetWithText(FilledButton, 'Subir 1 archivo')).onPressed;

void main() {
  setUpAll(prepararIdioma);

  testWidgets('sin elegir el líder no se puede subir nada', (tester) async {
    await abrir(tester, BackendFalso(), '/campanas/c1/documentos');
    await elegir(tester, [archivo('hoja-1.pdf')]);
    expect(find.text('Primero busca quién lo entrega.'), findsOne);
    expect(botonDeSubir(tester), isNull);
  });

  testWidgets('encontrar al líder en el directorio no pierde los archivos que ya estaban', (tester) async {
    final backend = BackendFalso()..encontrados.add(encontrado());
    await abrir(tester, backend, '/campanas/c1/documentos');
    await elegir(tester, [archivo('hoja-1.pdf')]);
    await buscar(tester, 'Celular', ' 300 000 0001 ');
    expect(backend.pedidosA('/directorio').single.url.queryParameters, {'celular': '300 000 0001'});
    expect(find.textContaining('L-0007, "La Mona", trabaja para Julio'), findsOne);
    expect(find.textContaining('Ha entregado 3 documentos'), findsOne);
    await tester.tap(find.text('Es este'));
    await tester.pumpAndSettle();
    expect(find.text('hoja-1.pdf'), findsOne);
    expect(find.text('Documentos de Marta'), findsOne);
    expect(botonDeSubir(tester), isNotNull);
  });

  testWidgets('si no está, se inscribe con lo ya escrito y queda elegido', (tester) async {
    final backend = BackendFalso();
    await abrir(tester, backend, '/campanas/c1/documentos');
    await elegir(tester, [archivo('hoja-1.pdf')]);
    await buscar(tester, 'Nombre o apodo', 'Pablo');
    expect(find.text('Nadie de esta campaña coincide.'), findsOne);
    await tester.tap(find.text('Inscribirlo'));
    await tester.pumpAndSettle();
    await tester.tap(find.widgetWithText(FilledButton, 'Inscribir'));
    await tester.pumpAndSettle();
    expect(find.text('Documentos de Pablo'), findsOne);
    expect(find.text('Falta su cédula y su celular. Con eso es más fácil reconocerlo la próxima vez.'), findsOne);
    expect(botonDeSubir(tester), isNotNull);
  });

  testWidgets('cambiar lo buscado esconde lo encontrado', (tester) async {
    await abrir(tester, BackendFalso()..encontrados.add(encontrado()), '/campanas/c1/documentos');
    await buscar(tester, 'Nombre o apodo', 'Marta');
    expect(find.text('Es este'), findsOne);
    await tester.enterText(find.widgetWithText(TextField, 'Nombre o apodo'), 'Pablo');
    await tester.pumpAndSettle();
    expect(find.text('Es este'), findsNothing);
  });

  testWidgets('queda anotado quién recibió el listado', (tester) async {
    final backend = BackendFalso();
    await abrir(tester, backend, '/campanas/c1/documentos?lider=marta');
    await elegir(tester, [archivo('hoja-1.pdf')]);
    await tester.enterText(find.widgetWithText(TextField, 'Quién lo recibe (opcional)'), 'Rosa');
    await tester.tap(find.text('Subir 1 archivo'));
    await tester.pumpAndSettle();
    expect(backend.pedidosA('/lideres/marta/documentos').single.url.queryParameters['recibidoPor'], 'Rosa');
    expect(find.textContaining('Lo recibió Rosa'), findsOne);
  });

  testWidgets('sube cada archivo al líder elegido, y el que falla queda con su motivo', (tester) async {
    final backend = BackendFalso()..noSirven.add('foto.heic');
    await abrir(tester, backend, '/campanas/c1/documentos?lider=marta');
    await elegir(tester, [archivo('hoja-1.pdf'), archivo('foto.heic'), archivo('hoja-2.pdf')]);
    await tester.tap(find.text('Subir 3 archivos'));
    await tester.pumpAndSettle();

    final subidas = backend.pedidosA('/lideres/marta/documentos').toList();
    expect(subidas, hasLength(3));
    expect(subidas.first.body, '%PDF-inventado');
    expect(subidas.first.headers['Content-Type'], startsWith('application/octet-stream'));
    expect(subidas.first.url.queryParameters['entregadoEl'], DateTime.now().toIso8601String().substring(0, 10));

    expect(find.text('2 documentos guardados de Marta.'), findsOne);
    expect(find.text('Ese formato no se puede leer.'), findsOne);
    expect(find.text('Subir 1 archivo'), findsOne);
    expect(find.byTooltip('Abrir hoja-1.pdf'), findsOne);
    expect(find.byTooltip('Abrir foto.heic'), findsNothing);
  });

  testWidgets('retirar pide el motivo y lo deja a la vista', (tester) async {
    final backend = BackendFalso();
    await abrir(tester, backend, '/campanas/c1/documentos?lider=marta');
    await elegir(tester, [archivo('hoja-1.pdf')]);
    await tester.tap(find.text('Subir 1 archivo'));
    await tester.pumpAndSettle();
    await tester.tap(find.byTooltip('Retirar hoja-1.pdf'));
    await tester.pumpAndSettle();
    await tester.enterText(find.widgetWithText(TextField, 'Motivo'), 'Era de Julio');
    await tester.pumpAndSettle();
    await tester.tap(find.widgetWithText(FilledButton, 'Retirar'));
    await tester.pumpAndSettle();
    expect(find.textContaining('Retirado. Motivo: Era de Julio', findRichText: true), findsOne);
    expect(find.byTooltip('Retirar hoja-1.pdf'), findsNothing);
  });

  testWidgets('en una campaña cerrada se ven los documentos, pero no se suben', (tester) async {
    await abrir(tester, BackendFalso()..estadoCampana = 'CERRADA', '/campanas/c1/documentos');
    expect(find.text('Elegir archivos'), findsNothing);
    expect(find.text('Todavía no hay documentos.'), findsOne);
  });

  testWidgets('cabe en un celular', (tester) async {
    await abrir(tester, BackendFalso(), '/campanas/c1/documentos?lider=marta', pantalla: const Size(360, 740));
    await elegir(tester, [archivo('una-hoja-con-un-nombre-bastante-largo-de-la-entrega-del-lunes.pdf')]);
    expect(find.text('Subir 1 archivo'), findsOne);
  });
}
