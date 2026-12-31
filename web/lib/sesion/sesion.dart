import 'package:material_ui/material_ui.dart';

import '../datos/api.dart';
import '../datos/modelos.dart';

/// Quién entró. Sirve para no mostrar lo que no puede usar; lo que de verdad lo impide es el backend.
class Sesion extends ChangeNotifier {
  Sesion(this._api) {
    _api.alTerminarSesion = () => _poner(null);
    consultar();
  }

  final Api _api;

  /// `null` si nadie ha entrado.
  UsuarioActual? usuario;

  /// Falso mientras no se sepa si ya había entrado, por ejemplo al recargar la página.
  bool lista = false;

  /// Por qué no se pudo saber.
  String? error;

  Future<void> consultar() async {
    lista = false;
    error = null;
    notifyListeners();
    try {
      usuario = await _api.sesion();
      lista = true;
    } on ErrorDeApi catch (e) {
      error = e.mensaje;
    }
    notifyListeners();
  }

  Future<void> entrar(String usuario, String clave) async => _poner(await _api.entrar(usuario, clave));

  Future<void> cambiarClave({required String actual, required String nueva}) async =>
      _poner(await _api.cambiarClave(actual: actual, nueva: nueva));

  Future<void> salir() async {
    await _api.salir();
    _poner(null);
  }

  void _poner(UsuarioActual? nuevo) {
    usuario = nuevo;
    notifyListeners();
  }

  bool puede(Permiso permiso) => usuario?.permisos.contains(permiso) ?? false;

  /// El candidato y su asistente: para ellos no hay más campañas.
  bool get deUnaSolaCampana => usuario?.rol.deUnaSolaCampana ?? false;

  /// A dónde llevar a quien pida [ruta], o `null` si puede ir.
  String? desviar(Uri ruta) {
    if (!lista) return null;
    final quien = usuario;
    if (quien == null) {
      if (ruta.path == '/entrar') return null;
      // Para seguir donde iba, si la sesión se venció a mitad del trabajo.
      return Uri(path: '/entrar', queryParameters: ruta.path == '/' ? null : {'volver': '$ruta'}).toString();
    }
    if (quien.debeCambiarClave) return ruta.path == '/clave' ? null : '/clave';
    if (ruta.path == '/entrar') return ruta.queryParameters['volver'] ?? '/';
    if (ruta.path == '/usuarios' && !puede(Permiso.administrar)) return '/';
    if (ruta.pathSegments case ['campanas', final id, final seccion]) {
      final cerrada = switch (seccion) {
        'revision' => !puede(Permiso.procesar),
        'documentos' => !puede(Permiso.recibir),
        _ => false,
      };
      if (cerrada) return '/campanas/$id/resultados';
    }
    return null;
  }

  static Sesion de(BuildContext context) => context.dependOnInheritedWidgetOfExactType<ConSesion>()!.notifier!;
}

class ConSesion extends InheritedNotifier<Sesion> {
  const ConSesion({required Sesion sesion, required super.child, super.key}) : super(notifier: sesion);
}
