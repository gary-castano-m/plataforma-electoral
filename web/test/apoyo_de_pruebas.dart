import 'dart:convert';

import 'package:flutter_test/flutter_test.dart';
import 'package:http/http.dart' as http;
import 'package:http/testing.dart';
import 'package:intl/date_symbol_data_local.dart';
import 'package:intl/intl.dart';
import 'package:material_ui/material_ui.dart';
import 'package:plataforma_web/datos/api.dart';
import 'package:plataforma_web/main.dart';

/// Un backend de mentira, con la misma forma de respuestas del real. Guarda lo que se le pidió, para poder
/// comprobar que la web pidió lo correcto.
class BackendFalso {
  final pedidos = <http.Request>[];
  String estadoCampana = 'ACTIVA';
  bool apagado = false;
  bool sinExplicacion = false;

  /// Si no es `null`, la confirmación se rechaza con este texto.
  String? rechazo;

  /// Los nombres que el backend no acepta al subir.
  final noSirven = <String>{};
  final documentos = <Map<String, dynamic>>[];

  /// Los que quedan por revisar.
  final pendientes = [
    apoyo('p1', 'Sara', cedulaLeida: '7900000601', nombre: 'Iván Prueba', situacion: 'POR_REVISAR'),
    apoyo('p2', 'Sara', cedula: '1900000602', nombre: 'Nora Prueba', situacion: 'POR_REVISAR'),
  ];

  Api get api => Api(cliente: MockClient(_responder), base: Uri.parse('http://prueba/'));

  Iterable<http.Request> pedidosA(String final_) => pedidos.where((p) => p.url.path.endsWith(final_));

  Future<http.Response> _responder(http.Request pedido) async {
    pedidos.add(pedido);
    if (apagado) throw http.ClientException('sin conexión');
    final ruta = pedido.url.path;
    if (ruta == '/api/campanas') {
      return _json([
        {'id': 'c1', 'nombre': 'Campaña A', 'estado': estadoCampana},
      ]);
    }
    if (ruta.endsWith('/lideres')) {
      return _json([
        {'id': 'marta', 'nombre': 'Marta', 'liderPadreId': null, 'grupoId': 'g1'},
        {'id': 'sara', 'nombre': 'Sara', 'liderPadreId': 'marta', 'grupoId': null},
        {'id': 'julio', 'nombre': 'Julio', 'liderPadreId': null, 'grupoId': null},
      ]);
    }
    if (ruta.endsWith('/explicacion')) {
      if (sinExplicacion) return _json({'status': 500}, 500);
      return _json({
        'entregados': 13,
        'restas': [
          {
            'motivo': 'HOJA_REPETIDA',
            'cantidad': 2,
            'explicacion': 'Están en 1 hoja que ya se había entregado.',
            'detalle': [
              'Marta: la hoja del 22/12/2026 (martes.pdf, hoja 4) es la misma del 21/12/2026. No se sumaron 2.',
            ],
          },
          {
            'motivo': 'REGISTRO_REPETIDO',
            'cantidad': 1,
            'explicacion': 'Venía suelto en otra hoja.',
            'detalle': <String>[],
          },
        ],
        'cuentan': 10,
        'resumen': '',
      });
    }
    final deSara = totales(sinValidar: 12, porRevisar: pendientes.length);
    if (ruta.endsWith('/grupos/resumen')) {
      return _json([
        {
          'grupoId': 'g1',
          'nombre': 'Nueva Generación',
          'lideres': 1,
          'sublideres': 1,
          'totales': totales(sinValidar: 20, repetidosPrimero: 2, duplicados: 3, porRevisar: pendientes.length),
        },
      ]);
    }
    if (ruta.endsWith('/resumen')) {
      return _json([
        {
          'liderId': 'marta',
          'nombre': 'Marta',
          'liderPadreId': null,
          'propio': totales(sinValidar: 8, repetidosPrimero: 2, duplicados: 3),
          'conSublideres': totales(sinValidar: 20, repetidosPrimero: 2, duplicados: 3, porRevisar: pendientes.length),
        },
        {'liderId': 'sara', 'nombre': 'Sara', 'liderPadreId': 'marta', 'propio': deSara, 'conSublideres': deSara},
        {
          'liderId': 'julio',
          'nombre': 'Julio',
          'liderPadreId': null,
          'propio': totales(sinValidar: 5, repetidosDespues: 2),
          'conSublideres': totales(sinValidar: 5, repetidosDespues: 2),
        },
      ]);
    }
    if (ruta.endsWith('/apoyos')) {
      if (pedido.url.queryParameters['estado'] == 'POR_REVISAR') return _json(pendientes);
      return _json([
        apoyo(
          'a1',
          'Marta',
          cedula: '1900000101',
          nombre: 'Ana Prueba',
          situacion: 'REPETIDO_PRIMERO',
          advertencia: 'Repetida: después también la entregó Julio. Cuenta aquí.',
        ),
      ]);
    }
    if (ruta.endsWith('/documentos')) {
      if (pedido.method == 'GET') return _json(documentos);
      final nombre = pedido.url.queryParameters['nombre']!;
      if (noSirven.contains(nombre)) return _json({'status': 400, 'detail': 'Ese formato no se puede leer.'}, 400);
      final nuevo = {
        'id': 'd${documentos.length}',
        'liderId': pedido.url.pathSegments[4],
        'entregadoPor': 'Marta',
        'entregadoEl': pedido.url.queryParameters['entregadoEl'],
        'nombre': nombre,
        'tamano': pedido.bodyBytes.length,
        'estado': 'POR_LEER',
        'explicacion': 'Guardado. Falta leer sus registros.',
      };
      documentos.insert(0, nuevo);
      return _json(nuevo, 201);
    }
    if (ruta.endsWith('/retiro')) {
      final documento = documentos.firstWhere((d) => d['id'] == pedido.url.pathSegments[4]);
      final motivo = (jsonDecode(pedido.body) as Map<String, dynamic>)['motivo'];
      documento.addAll({'estado': 'RETIRADO', 'explicacion': 'Motivo: $motivo'});
      return _json(documento);
    }
    if (rechazo case final motivo?) return _json({'status': 400, 'detail': motivo}, 400);
    final id = pedido.url.pathSegments[4];
    final resuelto = pendientes.firstWhere((p) => p['id'] == id);
    pendientes.remove(resuelto);
    return _json({...resuelto, 'situacion': 'SIN_VALIDAR', 'advertencia': 'No se repite.'});
  }

  static http.Response _json(Object cuerpo, [int codigo = 200]) =>
      http.Response.bytes(utf8.encode(jsonEncode(cuerpo)), codigo);
}

Map<String, dynamic> totales({
  int sinValidar = 0,
  int repetidosPrimero = 0,
  int repetidosDespues = 0,
  int duplicados = 0,
  int porRevisar = 0,
}) => {
  for (final (nombre, cantidad) in [
    ('sinValidar', sinValidar),
    ('repetidosPrimero', repetidosPrimero),
    ('repetidosDespues', repetidosDespues),
    ('duplicados', duplicados),
    ('porRevisar', porRevisar),
    ('descartados', 0),
  ])
    nombre: {'cantidad': cantidad, 'porcentaje': 0},
};

Map<String, dynamic> apoyo(
  String id,
  String entregadoPor, {
  required String nombre,
  required String situacion,
  String? cedula,
  String? cedulaLeida,
  String? advertencia,
}) => {
  'id': id,
  'entregadoPor': entregadoPor,
  'cedula': cedula,
  'nombre': nombre,
  'celular': null,
  'puestoReportado': null,
  'cedulaLeida': cedulaLeida ?? cedula ?? '',
  'nombreLeido': nombre,
  'origen': 'FOTO',
  'procedencia': {'entregadoEl': '2026-12-21', 'archivo': 'lunes.pdf', 'hoja': 2, 'renglon': 5},
  'situacion': situacion,
  'advertencia': advertencia,
};

Future<void> prepararIdioma() async {
  Intl.defaultLocale = 'es_CO';
  await initializeDateFormatting('es_CO');
}

Future<void> abrir(
  WidgetTester tester,
  BackendFalso backend,
  String ruta, {
  Size pantalla = const Size(1300, 1400),
}) async {
  tester.view.physicalSize = pantalla;
  tester.view.devicePixelRatio = 1;
  addTearDown(tester.view.reset);
  await tester.pumpWidget(PlataformaWeb(api: backend.api, rutaInicial: ruta, key: UniqueKey()));
  await tester.pumpAndSettle();
}
