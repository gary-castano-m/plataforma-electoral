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
  String nombreCampana = 'Campaña A';
  Map<String, dynamic>? territorio;

  /// Lo demás de la ficha: el candidato, el aval y el color.
  Map<String, dynamic> ficha = {};
  bool sinPartidos = false;

  /// Lo que respondió la Registraduría sobre el registro confirmado.
  Map<String, dynamic>? censo;
  bool apagado = false;
  bool sinExplicacion = false;
  bool sinAlertas = false;
  final alertas = <Map<String, dynamic>>[];

  /// Si no es `null`, la confirmación se rechaza con este texto.
  String? rechazo;

  /// Con lo que responde el directorio, busquen lo que busquen.
  final encontrados = <Map<String, dynamic>>[];

  /// Si no es `null`, inscribir a alguien se contesta con esta pregunta hasta que digan que es otra persona.
  String? pregunta;
  final porAclarar = <Map<String, dynamic>>[];
  final _inscritos = <Map<String, dynamic>>[];

  /// Lo que se sabe de la calidad de lo entregado, para cualquier líder.
  Map<String, dynamic> medicion = medicionDe();
  bool sinMedicion = false;
  final porReevaluar = <Map<String, dynamic>>[];

  /// Las otras campañas a las que podría asignarse un documento.
  final paraAsignar = <Map<String, dynamic>>[];

  /// Los nombres que el backend no acepta al subir.
  final noSirven = <String>{};
  final documentos = <Map<String, dynamic>>[];

  /// Los que quedan por revisar.
  final pendientes = [
    apoyo('p1', 'Sara', cedulaLeida: '7900000601', nombre: 'Iván Prueba', situacion: 'POR_REVISAR'),
    apoyo('p2', 'Sara', cedula: '1900000602', nombre: 'Nora Prueba', situacion: 'POR_REVISAR'),
  ];

  final malEscritos = [
    apoyo('m1', 'Sara', cedulaLeida: '190000050', nombre: 'Eva Prueba', situacion: 'MAL_ESCRITA')
      ..['cedulaMalEscrita'] = '190000050',
  ];

  Map<String, dynamic> get confirmado => apoyo(
    'a1',
    'Marta',
    cedula: '1900000101',
    nombre: 'Ana Prueba',
    situacion: 'REPETIDO_PRIMERO',
    advertencia: 'Repetida: después también la entregó Julio. Cuenta aquí.',
  )..['censo'] = censo;

  /// Quién entró. `null` si nadie.
  Map<String, dynamic>? sesion = sesionDe('ADMINISTRADOR');

  /// Con la que se puede entrar, y a quién le abre.
  String clave = 'tres gatos en la azotea';
  Map<String, dynamic> quienEntra = sesionDe('ADMINISTRADOR');
  final usuarios = <Map<String, dynamic>>[usuario('u1', 'gary', 'Gary', 'ADMINISTRADOR')];

  http.Response _responderSesion(http.Request pedido) {
    final datos = pedido.body.isEmpty ? const <String, dynamic>{} : jsonDecode(pedido.body) as Map<String, dynamic>;
    switch (pedido.method) {
      case 'POST':
        if (datos['clave'] != clave) {
          return _json({'status': 401, 'detail': 'El usuario o la contraseña no son correctos.'}, 401);
        }
        sesion = quienEntra;
      case 'PUT':
        clave = datos['nueva'] as String;
        sesion = {...sesion!, 'debeCambiarClave': false};
      case 'DELETE':
        sesion = null;
        return http.Response('', 204);
    }
    return sesion == null ? _json({'status': 401, 'detail': 'Entra.'}, 401) : _json(sesion!);
  }

  http.Response _responderUsuarios(http.Request pedido) {
    if (pedido.method == 'GET') {
      return _json(
        pedido.url.path.endsWith('/actividad')
            ? [
                {'accion': 'Subió un documento', 'ocurrioEn': '2026-12-30T15:00:00Z', 'campana': 'Campaña A'},
              ]
            : usuarios,
      );
    }
    final datos = pedido.body.isEmpty ? const <String, dynamic>{} : jsonDecode(pedido.body) as Map<String, dynamic>;
    if (pedido.url.path == '/api/usuarios') {
      usuarios.add({...usuario('u2', '', '', ''), ...datos});
      return _json({'usuario': usuarios.last, 'claveTemporal': 'k7mp-x3qd-9hta'}, 201);
    }
    final cambiado = usuarios.firstWhere((u) => u['id'] == pedido.url.pathSegments[2])..addAll(datos);
    return _json(
      pedido.url.path.endsWith('/clave-temporal') ? {'usuario': cambiado, 'claveTemporal': 'k7mp-x3qd-9hta'} : cambiado,
    );
  }

  Api get api => Api(cliente: MockClient(_responder), base: Uri.parse('http://prueba/'));

  Iterable<http.Request> pedidosA(String final_) => pedidos.where((p) => p.url.path.endsWith(final_));

  Future<http.Response> _responder(http.Request pedido) async {
    pedidos.add(pedido);
    if (apagado) throw http.ClientException('sin conexión');
    final ruta = pedido.url.path;
    if (ruta.startsWith('/api/sesion')) return _responderSesion(pedido);
    if (sesion == null) return _json({'status': 401, 'detail': 'Tu sesión terminó. Entra otra vez.'}, 401);
    if (ruta.startsWith('/api/usuarios')) return _responderUsuarios(pedido);
    if (rechazo case final motivo? when pedido.method != 'GET') return _json({'status': 400, 'detail': motivo}, 400);
    if (ruta == '/api/campanas' && pedido.method == 'POST') {
      return _json(_guardarFicha((jsonDecode(pedido.body) as Map<String, dynamic>)['ficha']), 201);
    }
    if (ruta.endsWith('/directorio')) return _json(encontrados);
    if (ruta.startsWith('/api/identidades')) {
      if (pedido.method == 'GET') return _json(porAclarar);
      porAclarar.clear();
      return ruta.endsWith('/distincion') ? http.Response('', 204) : _json([]);
    }
    if (ruta.endsWith('/contacto')) return _json({'id': 'marta'});
    if (pedido.method == 'POST' && ruta.endsWith('/lideres')) {
      final datos = jsonDecode(pedido.body) as Map<String, dynamic>;
      if (pregunta case final pregunta? when datos['esOtraPersona'] != true) {
        return _json({'status': 409, 'detail': pregunta}, 409);
      }
      _inscritos.add(datos);
      return _json({'id': 'nuevo'}, 201);
    }
    if (ruta.endsWith('/grupo') || (pedido.method == 'POST' && ruta.endsWith('/grupos'))) {
      return _json({'id': 'nuevo'});
    }
    if (ruta.startsWith('/api/alertas')) {
      if (sinAlertas) return _json({'status': 500}, 500);
      if (ruta.endsWith('/personas')) {
        return _json([
          {'cedula': '1900000101', 'unNombre': 'Ana Prueba', 'otroNombre': 'Ana P.'},
        ]);
      }
      if (pedido.method == 'GET') return _json(alertas);
      return _json(alertas.removeAt(0));
    }
    if (ruta.endsWith('/cedula')) return _json({'id': 'marta'});
    if (ruta.endsWith('/ficha')) return _json(_guardarFicha(jsonDecode(pedido.body)));
    if (ruta == '/api/partidos') return sinPartidos ? _json({'status': 500}, 500) : _json([partidoVerde, partidoRojo]);
    if (ruta.endsWith('/validacion/puestos')) return http.Response('', 204);
    if (ruta == '/api/campanas') {
      return _json([_campana]);
    }
    if (ruta.endsWith('/lideres')) {
      return _json([
        {
          'id': 'marta',
          'codigo': 'L-0007',
          'nombre': 'Marta',
          'celular': '3000000001',
          'liderPadreId': null,
          'grupoId': 'g1',
        },
        {'id': 'sara', 'nombre': 'Sara', 'liderPadreId': 'marta', 'grupoId': null},
        {'id': 'julio', 'nombre': 'Julio', 'liderPadreId': null, 'grupoId': null},
      ]);
    }
    if (ruta.endsWith('/calidad')) return sinMedicion ? _json({'status': 500}, 500) : _json(medicion);
    if (ruta.endsWith('/por-reevaluar')) return _json(porReevaluar);
    if (ruta.endsWith('/campanas')) return _json(paraAsignar);
    if (ruta.contains('/campanas/', '/api/campanas/'.length)) {
      final datos = jsonDecode(pedido.body) as Map<String, dynamic>;
      if (pregunta case final pregunta? when datos['esOtraPersona'] != true) {
        return _json({'status': 409, 'detail': pregunta}, 409);
      }
      return http.Response('', 204);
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
        'archivosRepetidos': ['Marta: el archivo copia.pdf es idéntico al del 21/12/2026.'],
        'resumen': '',
      });
    }
    final deSara = totales(sinValidar: 12, porRevisar: pendientes.length, malEscritos: malEscritos.length);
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
        for (final inscrito in _inscritos)
          {
            'liderId': 'nuevo',
            'nombre': inscrito['nombre'],
            'liderPadreId': inscrito['liderPadreId'],
            'propio': totales(),
            'conSublideres': totales(),
          },
      ]);
    }
    if (ruta.endsWith('/apoyos')) {
      if (pedido.url.queryParameters['estado'] == 'POR_REVISAR') return _json(pendientes);
      if (pedido.url.queryParameters['estado'] == 'MAL_ESCRITA') return _json(malEscritos);
      return _json([confirmado]);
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
        'recibidoPor': pedido.url.queryParameters['recibidoPor'],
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
    if (ruta.endsWith('/correccion')) return _json(confirmado);
    final id = pedido.url.pathSegments[4];
    final resuelto = [...pendientes, ...malEscritos].firstWhere((p) => p['id'] == id);
    pendientes.remove(resuelto);
    malEscritos.remove(resuelto);
    if (ruta.endsWith('/mal-escrita')) {
      return _json({...resuelto, 'situacion': 'MAL_ESCRITA', 'advertencia': 'No cuenta: la cédula está mal escrita.'});
    }
    return _json({...resuelto, 'situacion': 'SIN_VALIDAR', 'advertencia': 'No se repite.'});
  }

  Map<String, dynamic> get _campana => {
    'id': 'c1',
    'nombre': nombreCampana,
    'estado': estadoCampana,
    'territorio': territorio,
    ...ficha,
  };

  Map<String, dynamic> _guardarFicha(dynamic datos) {
    final nueva = datos as Map<String, dynamic>;
    territorio = nueva['territorio'] as Map<String, dynamic>;
    final aval = nueva['aval'] as Map<String, dynamic>?;
    ficha = {
      'candidato': nueva['candidato'],
      'color': nueva['color'],
      'aval': aval == null
          ? null
          : {
              ...aval,
              'partido': [partidoVerde, partidoRojo].where((p) => p['codigo'] == aval['partido']).firstOrNull,
            },
    };
    return _campana;
  }

  static http.Response _json(Object cuerpo, [int codigo = 200]) =>
      http.Response.bytes(utf8.encode(jsonEncode(cuerpo)), codigo);
}

Map<String, dynamic> sesionDe(String rol, {bool debeCambiarClave = false}) => {
  'usuario': 'prueba',
  'nombre': 'Persona de Prueba',
  'rol': rol,
  'permisos': [
    'VER',
    if (rol != 'CLIENTE') 'RECIBIR',
    if (rol == 'ASISTENTE' || rol == 'ADMINISTRADOR') 'PROCESAR',
    if (rol == 'ADMINISTRADOR') 'ADMINISTRAR',
  ],
  'debeCambiarClave': debeCambiarClave,
};

Map<String, dynamic> usuario(String id, String usuario, String nombre, String rol) => {
  'id': id,
  'usuario': usuario,
  'nombre': nombre,
  'rol': rol,
  'campanas': <String>[],
  'activo': true,
  'debeCambiarClave': false,
  'ultimaEntradaEn': null,
};

/// Alguien del directorio que coincide con lo buscado.
Map<String, dynamic> encontrado() => {
  'lider': {'id': 'marta', 'codigo': 'L-0007', 'nombre': 'Marta', 'apodo': 'La Mona'},
  'trabajaPara': 'Julio',
  'motivo': 'CELULAR',
  'entregas': 3,
  'explicacion': 'Coincide el celular. Ha entregado 3 documentos; el último, el 21/12/2026.',
};

Map<String, dynamic> posibleMismo() => {
  'motivo': 'NOMBRE',
  'uno': {
    'campana': 'Edil - Eva Gil',
    'lider': {'id': 'marta'},
  },
  'otro': {
    'campana': 'Alcaldía - Luis Paz',
    'lider': {'id': 'm2'},
  },
  'pregunta': '¿Marta y Marta son la misma persona? Solo coincide el nombre.',
};

const partidoVerde = {'codigo': 'VERDE', 'nombre': 'Partido Verde de Prueba', 'color': '#2E9B3B', 'nota': null};
const partidoRojo = {
  'codigo': 'ROJO',
  'nombre': 'Partido Rojo de Prueba',
  'color': '#D8101B',
  'nota': 'Confirma si conserva la personería.',
};

Map<String, dynamic> medicionDe({List<Map<String, dynamic>> puestos = const []}) => {
  'calidad': {'porcentaje': 90.0, 'explicacion': 'De 10: 9 aparecen en el censo, voten donde voten, y 1 no aparece.'},
  'estimada': false,
  'aprovechamiento': {'porcentaje': 33.3, 'explicacion': 'De 9 que aparecen en el censo, 3 votan en el territorio.'},
  'repetidosConOtros': 2,
  'entregas': [
    for (final (dia, porcentaje) in [('2026-12-20', 80.0), ('2026-12-28', 95.0)])
      {
        'entregadoEl': dia,
        'calidad': {'porcentaje': porcentaje, 'explicacion': ''},
      },
  ],
  'puestos': puestos,
};

Map<String, dynamic> votos(
  String municipio,
  String puesto,
  int personas, {
  int cuentan = 0,
  int? registros,
  String? localidad,
  bool segunLaLista = false,
}) => {
  'departamento': 'BOLIVAR',
  'municipio': municipio,
  'localidad': localidad,
  'segunLaLista': segunLaLista,
  'puesto': puesto,
  'personas': personas,
  'cuentan': cuentan,
  'registros': registros ?? personas,
};

Map<String, dynamic> alerta() => {
  'tipo': 'MISMO_LIDER',
  'una': {'campanaId': 'c1', 'campana': 'Edil - Eva Gil', 'liderId': 'marta', 'nombre': 'Marta', 'registros': 10},
  'otra': {'campanaId': 'c2', 'campana': 'Edil - Luis Paz', 'liderId': 'm2', 'nombre': 'Marta', 'registros': 4},
  'personasEnComun': 1,
  'explicacion': 'Marta está en dos campañas de edil.',
};

Map<String, dynamic> totales({
  int sinValidar = 0,
  int repetidosPrimero = 0,
  int repetidosDespues = 0,
  int duplicados = 0,
  int porRevisar = 0,
  int malEscritos = 0,
}) => {
  for (final (nombre, cantidad) in [
    ('sinValidar', sinValidar),
    ('repetidosPrimero', repetidosPrimero),
    ('repetidosDespues', repetidosDespues),
    ('duplicados', duplicados),
    ('porRevisar', porRevisar),
    ('malEscritos', malEscritos),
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
  String? documentoId,
  String? motivoRevision,
  String archivo = 'lunes.pdf',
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
  'documentoId': documentoId,
  'motivoRevision': motivoRevision,
  'cedulaMalEscrita': null,
  'procedencia': {'entregadoEl': '2026-12-21', 'archivo': archivo, 'hoja': 2, 'renglon': 5},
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
