// Llena el backend de tu PC con una campaña inventada, para poder mirar la web con datos.
// Ningún nombre ni cédula es de una persona real. Cada vez que se corre crea una campaña nueva.
//
//   dart run herramientas/datos_de_prueba.dart
import 'dart:convert';
import 'dart:io';

import 'package:http/http.dart' as http;

final _api = Uri.parse('http://127.0.0.1:8090/api/campanas');
final _cliente = http.Client();

const _nombres = ['Ana', 'Luis', 'Rosa', 'Pedro', 'Elena', 'Jorge', 'Carmen', 'Iván', 'Sofía', 'Raúl', 'Nora'];
const _apellidos = ['Prueba', 'Ejemplo', 'Ficticio', 'Muestra', 'Ensayo', 'Inventado', 'Simulado'];

Future<void> main() async {
  try {
    await _llenar();
  } on http.ClientException {
    stderr.writeln('No hay backend en el puerto 8090. Enciéndelo primero (mira backend/README.md).');
    exitCode = 1;
  } finally {
    _cliente.close();
  }
}

Future<void> _llenar() async {
  final campana = (await _crear('', {'nombre': 'Campaña de prueba (datos inventados)'}))['id'] as String;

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

  await entregar(marta, _rango(300, 24), haceDias: 4, archivo: 'marta.xlsx');
  await entregar(sara, _rango(330, 18), haceDias: 3, archivo: 'sara.pdf');
  await entregar(luis, _rango(350, 9), haceDias: 3, archivo: 'luis.pdf');

  // Julio trae gente propia y 6 personas que Juan ya había entregado.
  await entregar(julio, [..._rango(400, 20), ..._rango(10, 6)], haceDias: 2, archivo: 'julio.docx');

  // Lo que se lee de una foto siempre queda por revisar.
  await entregar(marta, _rango(500, 3), haceDias: 1, archivo: 'foto de marta.jpg', origen: 'FOTO');
  await _apoyo(campana, sara, '7900000601', _nombre(601), 'FOTO', 1, 'foto de sara.jpg', 0);
  await _apoyo(campana, luis, '190000?602', _nombre(602), 'FOTO', 1, 'foto de luis.jpg', 0);
  await _apoyo(campana, luis, '1900000603', '', 'FOTO', 1, 'foto de luis.jpg', 1);

  stdout.writeln('Listo. Ábrela en http://localhost:8100/#/campanas/$campana/resultados');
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
  'entregadoEl': DateTime.now().subtract(Duration(days: haceDias)).toIso8601String().substring(0, 10),
  'archivo': archivo,
  'hoja': posicion ~/ 15 + 1,
  'renglon': posicion % 15 + 1,
});

Future<Map<String, dynamic>> _crear(String ruta, Map<String, Object?> datos) => _pedir('POST', ruta, datos);

Future<Map<String, dynamic>> _pedir(String metodo, String ruta, Map<String, Object?> datos) async {
  final pedido = http.Request(metodo, Uri.parse('$_api$ruta'))
    ..headers['Content-Type'] = 'application/json'
    ..body = jsonEncode(datos);
  final respuesta = await http.Response.fromStream(await _cliente.send(pedido));
  final cuerpo = utf8.decode(respuesta.bodyBytes);
  if (respuesta.statusCode >= 400) throw HttpException('$metodo $ruta: $cuerpo');
  return jsonDecode(cuerpo) as Map<String, dynamic>;
}
