import 'package:web/web.dart' as web;

/// La cookie que deja el backend para comprobar que un cambio sale de esta página: otra página no la puede leer. La de
/// la sesión tampoco se ve desde aquí, y así debe ser.
String? leerMarca() => web.document.cookie
    .split('; ')
    .where((c) => c.startsWith('XSRF-TOKEN='))
    .map((c) => Uri.decodeComponent(c.substring('XSRF-TOKEN='.length)))
    .firstOrNull;
