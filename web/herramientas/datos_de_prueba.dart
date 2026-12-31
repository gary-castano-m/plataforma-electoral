// Llena el backend de tu PC con dos campañas inventadas, para poder mirar la web con datos.
// Ningún nombre ni cédula es de una persona real. Cada vez que se corre crea dos campañas nuevas.
//
//   dart run herramientas/datos_de_prueba.dart
//
// Pide tu usuario y tu contraseña de administrador, porque solo tú puedes crear campañas.
import 'dart:convert';
import 'dart:io';

import 'package:http/http.dart' as http;

final _api = Uri.parse('http://127.0.0.1:8090/api/campanas');
final _cliente = http.Client();
final _cookies = <String, String>{};

const _nombres = ['Ana', 'Luis', 'Rosa', 'Pedro', 'Elena', 'Jorge', 'Carmen', 'Iván', 'Sofía', 'Raúl', 'Nora'];
const _apellidos = ['Prueba', 'Ejemplo', 'Ficticio', 'Muestra', 'Ensayo', 'Inventado', 'Simulado'];

Future<void> main() async {
  try {
    if (await _entrar()) await _llenar();
  } on http.ClientException {
    stderr.writeln('No hay backend en el puerto 8090. Enciéndelo primero (mira backend/README.md).');
    exitCode = 1;
  } finally {
    _cliente.close();
  }
}

Future<bool> _entrar() async {
  stdout.write('Usuario: ');
  final usuario = stdin.readLineSync() ?? '';
  stdout.write('Contraseña (no se ve mientras la escribes): ');
  // Si la entrada no es una terminal, no hay nada que ocultar.
  final terminal = stdin.hasTerminal;
  if (terminal) stdin.echoMode = false;
  final String clave;
  try {
    clave = stdin.readLineSync() ?? '';
  } finally {
    if (terminal) stdin.echoMode = true;
  }
  stdout.writeln();

  final direccion = _api.replace(path: '/api/sesion');
  // Sin haber entrado responde 401, pero entrega la marca que exige para recibir cambios.
  await _mandar(http.Request('GET', direccion));
  final respuesta = await _mandar(
    http.Request('POST', direccion)
      ..headers['Content-Type'] = 'application/json'
      ..body = jsonEncode({'usuario': usuario, 'clave': clave}),
  );
  final datos = jsonDecode(utf8.decode(respuesta.bodyBytes)) as Map<String, dynamic>;
  final problema = switch (datos) {
    _ when respuesta.statusCode != 200 => datos['detail'] ?? 'No se pudo entrar.',
    {'debeCambiarClave': true} => 'Esa contraseña es temporal: entra primero a la web y escoge la tuya.',
    {'rol': 'ADMINISTRADOR'} => null,
    _ => 'Solo el administrador puede crear campañas.',
  };
  if (problema == null) return true;
  stderr.writeln(problema);
  exitCode = 1;
  return false;
}

Future<void> _llenar() async {
  final campana =
      (await _crear('', {
            'ficha': {
              'candidato': 'Eva Prueba (datos inventados)',
              'territorio': {'cargo': 'CONCEJO', 'departamento': 'Bolívar', 'municipio': 'Cartagena'},
              'aval': {'tipo': 'COALICION', 'agrupacion': 'Unidos por la Prueba'},
              'color': '#6A2C91',
            },
          }))['id']
          as String;

  Future<String> lider(String nombre, [String? padre]) async =>
      (await _crear('/$campana/lideres', {'nombre': nombre, 'liderPadreId': padre}))['id'] as String;

  // Reparte a las personas en hojas de 15 renglones, como una planilla.
  Future<void> entregar(
    String liderId,
    List<int> personas, {
    required int haceDias,
    required String archivo,
    String origen = 'ARCHIVO',
  }) async {
    for (final (i, n) in personas.indexed) {
      await _apoyo(campana, liderId, '${1900000000 + n}', _nombre(n), origen, haceDias, archivo, i);
    }
  }

  final juan = await lider('Juan Prueba');
  final marta = await lider('Marta Prueba');
  final sara = await lider('Sara Prueba', marta);
  final luis = await lider('Luis Prueba', sara);
  final julio = await lider('Julio Prueba');

  final grupo = (await _crear('/$campana/grupos', {'nombre': 'Nueva Generación'}))['id'] as String;
  for (final id in [juan, marta]) {
    await _pedir('PUT', '/$campana/lideres/$id/grupo', {'grupoId': grupo});
  }

  // Juan entrega 10 hojas de 15. Después entrega 5 más, y 2 de ellas ya las había entregado.
  await entregar(juan, _rango(0, 150), haceDias: 5, archivo: 'primera entrega.pdf');
  await entregar(juan, [..._rango(150, 45), ..._rango(0, 30)], haceDias: 4, archivo: 'segunda entrega.pdf');

  await entregar(marta, _rango(700, 24), haceDias: 4, archivo: 'marta.xlsx');
  await entregar(sara, _rango(330, 18), haceDias: 3, archivo: 'sara.pdf');
  await entregar(luis, _rango(350, 9), haceDias: 3, archivo: 'luis.pdf');

  // Julio trae gente propia y 6 personas que Juan ya había entregado.
  await entregar(julio, [..._rango(400, 20), ..._rango(10, 6)], haceDias: 2, archivo: 'julio.docx');

  // Documentos subidos y ya leídos. Lo seguro entra de una vez, lo dudoso va a revisión con la hoja al lado y lo
  // que está mal escrito en la hoja no cuenta.
  await _leer(campana, marta, 'foto-planilla.jpg', [
    ('LISTO', '1.900.000.501', 'Persona Rojo Ficticia', null),
    ('DUDOSO', '1.900.000.50?', 'Persona Verde Ficticia', 'un dígito no se distingue'),
    ('DUDOSO', '45.000.583', 'Persona Azul Ficticia', 'las lecturas no coinciden'),
    ('LISTO', '1.900.000.504', 'Persona Blanco Ficticia', null),
    ('DUDOSO', '190.000.050', 'Persona Negro Ficticia', 'las lecturas no coinciden'),
  ]);
  await _leer(campana, sara, 'listado-pdf.pdf', [
    ('LISTO', '1900000301', 'Persona Ficticia Alfa', null),
    ('LISTO', '1900000302', 'Persona Ficticia Beta', null),
    ('LISTO', '1900000303', 'Persona Ficticia Gama', null),
    ('DUDOSO', '7900000304', 'Persona Ficticia Delta', 'las lecturas no coinciden'),
  ]);
  await _leer(campana, julio, 'Julio Castro Prueba/listado-parrafos.docx', [
    ('LISTO', '1.900.000.201', 'Rosa Elena Vega Ficticia', null),
    ('LISTO', '80000202', 'Iván Mora Inventado', null),
    ('MAL_ESCRITO', '190000020', 'Pedro Rojas Modelo', null),
  ]);

  // Lo que se registra a mano desde una foto, sin un documento, también queda por revisar.
  await _apoyo(campana, luis, '190000?602', _nombre(602), 'FOTO', 1, 'foto de luis.jpg', 0);
  await _apoyo(campana, luis, '1900000603', '', 'FOTO', 1, 'foto de luis.jpg', 1);

  // Unos ya se consultaron y otros no. Con las mismas personas, el total cambia según el cargo de la ficha.
  for (final MapEntry(key: puesto, value: localidad) in _localidades.entries) {
    await _enviar('PUT', '/$campana/validacion/puestos', {
      'municipio': 'CARTAGENA',
      'puesto': puesto,
      'localidad': localidad,
    });
  }
  for (final n in [..._rango(0, 160), ..._rango(700, 24), ..._rango(330, 18), ..._rango(400, 20)]) {
    await _consultar(campana, n, _respuesta(n));
  }

  await _calidad(campana);
  await _crear('', {
    'ficha': {
      'candidato': 'Gil Prueba (datos inventados)',
      'territorio': {'cargo': 'GOBERNACION', 'departamento': 'Bolívar'},
    },
  });

  stdout.writeln('Listo. Ábrela en http://localhost:8100/#/campanas/$campana/resultados');
}

/// Dos líderes que con un solo porcentaje se verían igual de malos, y no lo son. A Rita casi toda la gente le vota en los
/// pueblos: no le sirve al concejo, pero sí a la gobernación. A Omar le falla la mitad de las cédulas.
Future<void> _calidad(String campana) async {
  final rita = (await _crear('/$campana/lideres', {'nombre': 'Rita Prueba'}))['id'] as String;
  final omar = (await _crear('/$campana/lideres', {'nombre': 'Omar Prueba'}))['id'] as String;

  final mixto = [for (final n in _rango(800, 40)) ('LISTO', '${1900000000 + n}', _nombre(n), null)];
  await _leer(
    campana,
    rita,
    'listado de los pueblos.csv',
    mixto,
    contenido: utf8.encode([for (final (_, cedula, nombre, _) in mixto) '$cedula,$nombre'].join('\n')),
  );
  for (final n in _rango(800, 40)) {
    await _consultar(campana, n, switch (n % 4) {
      _ when n == 839 => _fueraDelCenso,
      0 => _enCenso('BOLIVAR', 'CARTAGENA', _localidades.keys.first, n),
      1 => _enCenso('BOLIVAR', 'TURBACO', 'COLEGIO DE PRUEBA DE TURBACO', n),
      2 => _enCenso('BOLIVAR', 'ARJONA', 'COLEGIO DE PRUEBA DE ARJONA', n),
      _ => _enCenso('BOLIVAR', 'MAGANGUE', 'COLEGIO DE PRUEBA DE MAGANGUE', n),
    });
  }

  // De la primera entrega sirven 8 de 20, y de la segunda 12 de 20: sigue mal, pero mejora.
  for (final (desde, buenos, haceDias) in [(900, 8, 9), (920, 12, 2)]) {
    for (final (i, n) in _rango(desde, 20).indexed) {
      await _apoyo(campana, omar, '${1900000000 + n}', _nombre(n), 'ARCHIVO', haceDias, 'omar $desde.xlsx', i);
      await _consultar(
        campana,
        n,
        i < buenos ? _enCenso('BOLIVAR', 'CARTAGENA', _localidades.keys.first, n) : _fueraDelCenso,
      );
    }
  }
}

Future<void> _consultar(String campana, int n, Map<String, String> respuesta) =>
    _enviar('POST', '/$campana/validacion', {'cedula': '${1900000000 + n}', ...respuesta});

const _fueraDelCenso = {'resultado': 'FUERA_DEL_CENSO', 'novedad': 'No se encuentra en el censo (respuesta inventada)'};

Map<String, String> _enCenso(String departamento, String municipio, String puesto, int n) => {
  'resultado': 'EN_CENSO',
  'departamento': departamento,
  'municipio': municipio,
  'puesto': puesto,
  'mesa': '${n % 12 + 1}',
};

/// Los puestos inventados de Cartagena, uno por localidad.
const _localidades = {
  'COLEGIO DE PRUEBA DEL CENTRO': 'Histórica y del Caribe Norte',
  'COLEGIO DE PRUEBA DE LA VIRGEN': 'De la Virgen y Turística',
  'COLEGIO DE PRUEBA DE LA BAHIA': 'Industrial y de la Bahía',
};

/// Lo que habría respondido la Registraduría. De cada 10: 7 votan en Cartagena, 1 en Turbaco, 1 en Montería y 1 no
/// está en el censo.
Map<String, String> _respuesta(int n) {
  Map<String, String> en(String departamento, String municipio, String puesto) =>
      _enCenso(departamento, municipio, puesto, n);
  final puestos = _localidades.keys.toList();
  return switch (n % 10) {
    0 || 1 || 2 => en('BOLIVAR', 'CARTAGENA', puestos[0]),
    3 || 4 => en('BOLIVAR', 'CARTAGENA', puestos[1]),
    5 || 6 => en('BOLIVAR', 'CARTAGENA', puestos[2]),
    7 => en('BOLIVAR', 'TURBACO', 'COLEGIO DE PRUEBA DE TURBACO'),
    8 => en('CORDOBA', 'MONTERIA', 'COLEGIO DE PRUEBA DE MONTERIA'),
    _ => _fueraDelCenso,
  };
}

List<int> _rango(int desde, int cuantos) => List.generate(cuantos, (i) => desde + i);

String _nombre(int n) =>
    '${_nombres[n % _nombres.length]} ${_apellidos[n % _apellidos.length]} ${_apellidos[n ~/ 7 % _apellidos.length]}';

Future<void> _apoyo(
  String campana,
  String lider,
  String cedula,
  String nombre,
  String origen,
  int haceDias,
  String archivo,
  int posicion,
) => _crear('/$campana/apoyos', {
  'liderId': lider,
  'cedula': cedula,
  'nombre': nombre,
  'puestoReportado': 'Colegio de Prueba',
  'origen': origen,
  'entregadoEl': _dia(haceDias),
  'archivo': archivo,
  'hoja': posicion ~/ 15 + 1,
  'renglon': posicion % 15 + 1,
});

/// Sube un documento y guarda lo que se leyó de él. Sin [contenido], es uno de los listados inventados del extractor.
Future<void> _leer(
  String campana,
  String lider,
  String archivo,
  List<(String resultado, String cedula, String nombre, String? motivo)> renglones, {
  List<int>? contenido,
}) async {
  final deMuestra = File.fromUri(Platform.script.resolve('../../extractor/samples/listados/$archivo'));
  final subida = Uri.parse('$_api/$campana/lideres/$lider/documentos')
      .replace(queryParameters: {'nombre': archivo.split('/').last, 'entregadoEl': _dia(1)});
  final documento = await _responder(
    http.Request('POST', subida)
      ..headers['Content-Type'] = 'application/octet-stream'
      ..bodyBytes = contenido ?? await deMuestra.readAsBytes(),
  );
  await _crear('/$campana/documentos/${documento['id']}/lectura', {
    'renglones': [
      for (final (i, (resultado, cedula, nombre, motivo)) in renglones.indexed)
        {'resultado': resultado, 'cedula': cedula, 'nombre': nombre, 'motivo': motivo, 'hoja': 1, 'renglon': i + 1},
    ],
  });
}

String _dia(int haceDias) => DateTime.now().subtract(Duration(days: haceDias)).toIso8601String().substring(0, 10);

Future<Map<String, dynamic>> _crear(String ruta, Map<String, Object?> datos) => _pedir('POST', ruta, datos);

Future<Map<String, dynamic>> _pedir(String metodo, String ruta, Map<String, Object?> datos) async =>
    jsonDecode(await _enviar(metodo, ruta, datos)) as Map<String, dynamic>;

Future<String> _enviar(String metodo, String ruta, Map<String, Object?> datos) => _texto(
  http.Request(metodo, Uri.parse('$_api$ruta'))
    ..headers['Content-Type'] = 'application/json'
    ..body = jsonEncode(datos),
);

Future<Map<String, dynamic>> _responder(http.Request pedido) async =>
    jsonDecode(await _texto(pedido)) as Map<String, dynamic>;

Future<String> _texto(http.Request pedido) async {
  final respuesta = await _mandar(pedido);
  final cuerpo = utf8.decode(respuesta.bodyBytes);
  if (respuesta.statusCode >= 400) throw HttpException('${pedido.method} ${pedido.url.path}: $cuerpo');
  return cuerpo;
}

/// Manda las cookies como lo haría un navegador, y guarda las que lleguen.
Future<http.Response> _mandar(http.Request pedido) async {
  pedido.headers['Cookie'] = [for (final MapEntry(:key, :value) in _cookies.entries) '$key=$value'].join('; ');
  if (_cookies['XSRF-TOKEN'] case final marca?) pedido.headers['X-XSRF-TOKEN'] = marca;
  final respuesta = await http.Response.fromStream(await _cliente.send(pedido));
  for (final linea in respuesta.headersSplitValues['set-cookie'] ?? const <String>[]) {
    final cookie = Cookie.fromSetCookieValue(linea);
    _cookies[cookie.name] = cookie.value;
  }
  return respuesta;
}
