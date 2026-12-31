import 'dart:convert';

import 'package:flutter_test/flutter_test.dart';
import 'package:material_ui/material_ui.dart';
import 'package:plataforma_web/campanas/lugares.dart';
import 'package:plataforma_web/tema.dart';

import 'apoyo_de_pruebas.dart';

Finder _campo(String nombre) => find.widgetWithText(TextField, nombre);

Future<void> _tocar(WidgetTester tester, Finder que) async {
  await tester.ensureVisible(que);
  await tester.tap(que);
  await tester.pumpAndSettle();
}

Future<void> _elegir(WidgetTester tester, String lista, String opcion) async {
  await _tocar(tester, _campo(lista));
  // El menú también guarda una copia escondida de cada opción, para medirse.
  await _tocar(tester, find.widgetWithText(MenuItemButton, opcion).last);
}

Color _barra(WidgetTester tester) => tester
    .widget<Material>(find.ancestor(of: find.byTooltip('Actualizar'), matching: find.byType(Material)).at(1))
    .color!;

void main() {
  setUpAll(prepararIdioma);

  testWidgets('un edil dice su localidad y su partido, y la campaña queda con el color del partido', (tester) async {
    final backend = BackendFalso()..nombreCampana = 'Edil - Eva Gil';
    await abrir(tester, backend, '/');
    await _tocar(tester, find.text('Nueva campaña'));
    await _elegir(tester, '¿Para qué cargo es la campaña?', 'Edil');
    await tester.enterText(_campo('Nombre del candidato'), 'Eva Gil');
    await _elegir(tester, 'Departamento', 'Bolívar');
    // Propone Cartagena. Para cambiarlo, con unas letras basta, sin tildes ni mayúsculas.
    expect(find.text('Cartagena'), findsOne);
    await _tocar(tester, _campo('Municipio'));
    await tester.enterText(_campo('Municipio'), 'carta');
    await tester.pumpAndSettle();
    await _tocar(tester, find.widgetWithText(InkWell, 'Cartagena'));
    final crear = find.widgetWithText(FilledButton, 'Crear');
    expect(tester.widget<FilledButton>(crear).onPressed, isNull);
    await _tocar(tester, _campo('Localidad'));
    await _tocar(tester, find.widgetWithText(InkWell, 'De la Virgen y Turística'));
    await _elegir(tester, 'Partido político', 'Partido Verde de Prueba');
    await _tocar(tester, crear);

    final pedido = backend.pedidosA('/api/campanas').singleWhere((p) => p.method == 'POST');
    expect(jsonDecode(pedido.body), {
      'ficha': {
        'candidato': 'Eva Gil',
        'territorio': {
          'cargo': 'EDIL',
          'departamento': 'Bolívar',
          'municipio': 'Cartagena',
          'localidad': 'De la Virgen y Turística',
        },
        'aval': {'tipo': 'PARTIDO', 'partido': 'VERDE'},
      },
    });
    expect(find.text('Toda la campaña'), findsWidgets);
    expect(_barra(tester), const Color(0xFF2E9B3B));
  });

  testWidgets('una gobernación solo pide el departamento, y una coalición su nombre y su color', (tester) async {
    final backend = BackendFalso()..nombreCampana = 'Gobernación - Eva Gil';
    await abrir(tester, backend, '/campanas/c1/resultados');
    expect(find.textContaining('Falta decir a qué cargo aspira'), findsOne);
    await _tocar(tester, find.text('Completar la ficha del candidato'));
    expect(_campo('Municipio'), findsNothing);
    await _elegir(tester, 'Departamento', 'Bolívar');
    await _elegir(tester, 'Partido político', 'Una coalición');
    final guardar = find.widgetWithText(FilledButton, 'Guardar');
    expect(tester.widget<FilledButton>(guardar).onPressed, isNull);
    await tester.enterText(_campo('Nombre de la coalición'), 'Juntos');
    await _tocar(tester, find.byTooltip('Morado'));
    await _tocar(tester, guardar);
    // El cargo y el candidato salieron del nombre que ya tenía.
    expect(jsonDecode(backend.pedidosA('/ficha').single.body), {
      'candidato': 'Eva Gil',
      'territorio': {'cargo': 'GOBERNACION', 'departamento': 'Bolívar'},
      'aval': {'tipo': 'COALICION', 'agrupacion': 'Juntos'},
      'color': '#6A2C91',
    });
    expect(_barra(tester), const Color(0xFF6A2C91));
  });

  testWidgets('la ficha guardada se abre como quedó, avisa del partido y del cambio de nombre', (tester) async {
    final backend = BackendFalso()
      ..nombreCampana = 'Gobernación - Eva Gil'
      ..territorio = {'cargo': 'GOBERNACION', 'departamento': 'Bolívar'}
      ..ficha = {
        'candidato': 'Eva Gil',
        'color': null,
        'aval': {'tipo': 'PARTIDO', 'partido': partidoRojo, 'agrupacion': null},
      }
      ..sinPartidos = true;
    await abrir(tester, backend, '/campanas/c1/resultados');
    await _tocar(tester, find.text('Cambiar la ficha del candidato'));
    // Aunque la lista no cargue, conserva el que tenía.
    expect(find.textContaining('No cargó la lista de partidos'), findsOne);
    expect(find.text('Confirma si conserva la personería.'), findsOne);
    expect(find.textContaining('Antes se llamaba'), findsNothing);
    await tester.enterText(_campo('Nombre del candidato'), 'Eva Gil Paz');
    await tester.pumpAndSettle();
    expect(find.textContaining('Antes se llamaba "Gobernación - Eva Gil"'), findsOne);
    await _tocar(tester, find.widgetWithText(FilledButton, 'Guardar'));
    final enviado = jsonDecode(backend.pedidosA('/ficha').single.body) as Map<String, dynamic>;
    expect(enviado['aval'], {'tipo': 'PARTIDO', 'partido': 'ROJO'});
    expect(enviado.containsKey('color'), isFalse);
  });

  testWidgets('al presentar se puede pasar de edil a gobernación y de partido, sin salir de la presentación', (
    tester,
  ) async {
    final backend = BackendFalso()
      ..nombreCampana = 'Edil - Eva Gil'
      ..territorio = {'cargo': 'EDIL', 'departamento': 'Bolívar', 'municipio': 'Cartagena', 'localidad': 'Otra'}
      ..ficha = {
        'candidato': 'Eva Gil',
        'color': null,
        'aval': {'tipo': 'PARTIDO', 'partido': partidoVerde, 'agrupacion': null},
      };
    await abrir(tester, backend, '/campanas/c1/resultados');
    await _tocar(tester, find.byTooltip('Presentar'));
    await _tocar(tester, find.widgetWithText(FilledButton, 'Presentar'));
    expect(find.text('Agregar líder'), findsNothing);
    await _tocar(tester, find.text('Cambiar la ficha del candidato'));
    await _elegir(tester, '¿Para qué cargo es la campaña?', 'Gobernación');
    await _elegir(tester, 'Partido político', 'Partido Rojo de Prueba');
    expect(find.textContaining('carpeta de listados'), findsNothing);
    await _tocar(tester, find.widgetWithText(FilledButton, 'Guardar'));
    expect(_barra(tester), const Color(0xFFD8101B));
    expect(find.text('Gobernación: Bolívar'), findsOne);
    expect(find.byTooltip('Terminar la presentación'), findsOne);
  });

  test('se busca por cualquier parte del nombre, y lo que no está en la lista se puede escribir', () {
    expect(buscarLugar(municipiosDe('Bolívar'), 'MOMPOX'), ['Santa Cruz de Mompox']);
    expect(buscarLugar(municipiosDe('Bolívar'), 'maria'), ['María la Baja']);
    expect(municipiosDe('Bolívar'), hasLength(46));
    expect(municipiosDe('Sucre'), isEmpty);
    expect(localidadesDe('Turbaco'), isEmpty);
  });

  testWidgets('sin partido la barra queda neutra, y la entrada siempre', (tester) async {
    final backend = BackendFalso();
    await abrir(tester, backend, '/campanas/c1/resultados');
    expect(_barra(tester), Colores.papel);
  });

  test('con cualquier color, lo escrito se lee', () {
    for (var rojo = 0; rojo < 256; rojo += 15) {
      for (var verde = 0; verde < 256; verde += 15) {
        for (var azul = 0; azul < 256; azul += 15) {
          final color = ColorDeCampana(Color.fromARGB(255, rojo, verde, azul));
          expect(ColorDeCampana.contraste(color.fondo, color.encima), greaterThanOrEqualTo(4.5));
          expect(ColorDeCampana.contraste(color.comoTexto, Colores.fondo), greaterThanOrEqualTo(4.5));
        }
      }
    }
  });
}
