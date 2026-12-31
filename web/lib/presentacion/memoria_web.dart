import 'package:web/web.dart' as web;

const _clave = 'presentando';

/// Se guarda en la pestaña: dura al recargar y se olvida al cerrarla.
String? leer() => web.window.sessionStorage.getItem(_clave);

void guardar(String? campanaId) => campanaId == null
    ? web.window.sessionStorage.removeItem(_clave)
    : web.window.sessionStorage.setItem(_clave, campanaId);
