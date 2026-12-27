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

  Future<void> entregar(String liderId, Iterable<int> personas, {String origen = 'ARCHIVO'}) async {
    for (final n in personas) {
      await _apoyo(campana, liderId, '${1900000000 + n}', _nombre(n), origen);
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
  await entregar(juan, _rango(0, 150));
  await entregar(juan, _rango(150, 45));
  try {
    await entregar(juan, _rango(0, 30));
  } on HttpException {
    stdout.writeln('Este backend todavía no acepta duplicados del mismo líder (pull request 6): se omiten.');
  }

  await entregar(marta, _rango(300, 24));
  await entregar(sara, _rango(330, 18));
  await entregar(luis, _rango(350, 9));

  // Julio trae gente propia y 6 personas que Juan ya había entregado.
  await entregar(julio, _rango(400, 20));
  await entregar(julio, _rango(10, 6));

  // Lo que se lee de una foto siempre queda por revisar.
  await entregar(marta, _rango(500, 3), origen: 'FOTO');
  await _apoyo(campana, sara, '7900000601', _nombre(601), 'FOTO');
  await _apoyo(campana, luis, '190000?602', _nombre(602), 'FOTO');
  await _apoyo(campana, luis, '1900000603', '', 'FOTO');

  stdout.writeln('Listo. Ábrela en http://localhost:8100/#/campanas/$campana/resultados');
}

Iterable<int> _rango(int desde, int cuantos) => Iterable.generate(cuantos, (i) => desde + i);

String _nombre(int n) =>
    '${_nombres[n % _nombres.length]} ${_apellidos[n % _apellidos.length]} ${_apellidos[n ~/ 7 % _apellidos.length]}';

Future<void> _apoyo(String campana, String lider, String cedula, String nombre, String origen) => _crear(
  '/$campana/apoyos',
  {'liderId': lider, 'cedula': cedula, 'nombre': nombre, 'puestoReportado': 'Colegio de Prueba', 'origen': origen},
);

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
