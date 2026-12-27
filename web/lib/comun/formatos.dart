import 'package:intl/intl.dart';

final _entero = NumberFormat.decimalPattern('es_CO');
final _unDecimal = NumberFormat('0.0', 'es_CO');
final _dia = DateFormat('d MMM y, h:mm a', 'es_CO');

/// 1234 → 1.234
String cifra(int numero) => _entero.format(numero);

/// 86.66 → 86,7 %
String porcentaje(double numero) => '${_unDecimal.format(numero)} %';

final _soloDia = DateFormat('d MMM y', 'es_CO');

String dia(DateTime momento) => _soloDia.format(momento);

String diaYHora(DateTime momento) => _dia.format(momento);

/// 1900000101 → 1.900.000.101, como se escribe en Colombia.
String cedulaConPuntos(String cedula) => cedula.replaceAllMapped(RegExp(r'\B(?=(\d{3})+$)'), (_) => '.');

/// 1572864 → 1,5 MB
String peso(int bytes) =>
    bytes < 1024 * 1024 ? '${cifra((bytes / 1024).ceil())} KB' : '${_unDecimal.format(bytes / (1024 * 1024))} MB';

/// contar(1, 'registro', 'registros') → 1 registro
String contar(int numero, String uno, String varios) => '${cifra(numero)} ${numero == 1 ? uno : varios}';
