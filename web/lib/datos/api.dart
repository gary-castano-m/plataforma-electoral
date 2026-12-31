import 'dart:convert';
import 'dart:typed_data';

import 'package:http/http.dart' as http;

import 'modelos.dart';

/// Un error que se le puede mostrar tal cual a la persona.
class ErrorDeApi implements Exception {
  const ErrorDeApi(this.mensaje, {this.esConflicto = false, this.faltaEntrar = false});

  final String mensaje;

  /// Los datos sirven, pero chocan con lo que ya está. A veces basta con que la persona confirme.
  final bool esConflicto;

  /// Nadie ha entrado, o la sesión terminó.
  final bool faltaEntrar;

  @override
  String toString() => mensaje;
}

/// De quién se quieren ver los registros. Sin líder ni grupo, son los de toda la campaña.
class FiltroApoyos {
  const FiltroApoyos({this.liderId, this.conSublideres = false, this.grupoId, this.situacion, this.zona});

  final String? liderId;
  final bool conSublideres;
  final String? grupoId;

  /// `null` para todas.
  final Situacion? situacion;

  /// Solo los que votan ahí, según la Registraduría. `null` para todos.
  final Zona? zona;

  Map<String, String> get parametros => {
    'liderId': ?liderId,
    if (conSublideres) 'conSublideres': 'true',
    'grupoId': ?grupoId,
    // Estas tres no dependen de comparar con los demás registros. Pedirlas por estado es mucho más rápido.
    if (situacion case Situacion.porRevisar || Situacion.malEscrita || Situacion.descartado)
      'estado': situacion!.codigo
    else
      'situacion': ?situacion?.codigo,
    ...?zona?.parametros,
  };
}

/// El único lugar de la web que habla con el backend.
class Api {
  Api({required this._cliente, required this._base, this._marca = _sinMarca});

  static const registrosPorPagina = 50;

  final http.Client _cliente;
  final Uri _base;

  /// Lo que hay que devolverle al backend para que sepa que un cambio sale de esta página.
  final String? Function() _marca;

  static String? _sinMarca() => null;

  /// Se llama cuando el backend dice que ya no hay sesión.
  void Function()? alTerminarSesion;

  /// Quién entró, o `null` si nadie.
  Future<UsuarioActual?> sesion() async {
    try {
      return UsuarioActual.deJson(await _pedir('GET', _sesion) as Map<String, dynamic>);
    } on ErrorDeApi catch (error) {
      if (error.faltaEntrar) return null;
      rethrow;
    }
  }

  Future<UsuarioActual> entrar(String usuario, String clave) async => UsuarioActual.deJson(
    await _pedir('POST', _sesion, cuerpo: {'usuario': usuario, 'clave': clave}) as Map<String, dynamic>,
  );

  Future<UsuarioActual> cambiarClave({required String actual, required String nueva}) async => UsuarioActual.deJson(
    await _pedir('PUT', '$_sesion/clave', cuerpo: {'actual': actual, 'nueva': nueva}) as Map<String, dynamic>,
  );

  Future<void> salir() => _pedir('DELETE', _sesion);

  static const _sesion = '/api/sesion';

  Future<List<Usuario>> usuarios() async => _lista(await _pedir('GET', '/api/usuarios')).map(Usuario.deJson).toList();

  Future<ClaveEntregada> crearUsuario(DatosDeUsuario datos) async =>
      _clave(await _pedir('POST', '/api/usuarios', cuerpo: _deUsuario(datos)));

  Future<Usuario> cambiarUsuario(String id, DatosDeUsuario datos) async =>
      Usuario.deJson(await _pedir('PUT', '/api/usuarios/$id', cuerpo: _deUsuario(datos)) as Map<String, dynamic>);

  Future<Usuario> activarUsuario(String id, {required bool si}) async =>
      Usuario.deJson(await _pedir('PUT', '/api/usuarios/$id/activo', cuerpo: {'activo': si}) as Map<String, dynamic>);

  Future<ClaveEntregada> darClaveTemporal(String id) async =>
      _clave(await _pedir('POST', '/api/usuarios/$id/clave-temporal'));

  Future<List<Actividad>> actividad(String usuarioId, {int pagina = 0}) async => _lista(
    await _pedir(
      'GET',
      '/api/usuarios/$usuarioId/actividad',
      parametros: {'pagina': '$pagina', 'tamano': '$registrosPorPagina'},
    ),
  ).map(Actividad.deJson).toList();

  static Map<String, dynamic> _deUsuario(DatosDeUsuario datos) => {
    'usuario': datos.usuario,
    'nombre': datos.nombre,
    'rol': datos.rol.codigo,
    'campanas': [...datos.campanas],
  };

  static ClaveEntregada _clave(Object? json) {
    final datos = json as Map<String, dynamic>;
    return (usuario: Usuario.deJson(datos['usuario'] as Map<String, dynamic>), clave: datos['claveTemporal'] as String);
  }

  Future<List<Campana>> campanas() async => _lista(await _pedir('GET', '/api/campanas')).map(Campana.deJson).toList();

  Future<List<Partido>> partidos() async => _lista(await _pedir('GET', '/api/partidos')).map(Partido.deJson).toList();

  Future<Campana> crearCampana(Ficha ficha) async =>
      Campana.deJson(await _pedir('POST', '/api/campanas', cuerpo: {'ficha': _deFicha(ficha)}) as Map<String, dynamic>);

  Future<Campana> cambiarFicha(String campanaId, Ficha ficha) async => Campana.deJson(
    await _pedir('PUT', '/api/campanas/$campanaId/ficha', cuerpo: _deFicha(ficha)) as Map<String, dynamic>,
  );

  static Map<String, dynamic> _deFicha(Ficha ficha) => {
    'candidato': ficha.candidato,
    'territorio': {
      'cargo': ficha.territorio.cargo.name.toUpperCase(),
      'departamento': ficha.territorio.departamento,
      'municipio': ?ficha.territorio.municipio,
      'localidad': ?ficha.territorio.localidad,
    },
    if (ficha.aval case final aval?)
      'aval': {'tipo': aval.tipo.name.toUpperCase(), 'partido': ?aval.partido?.codigo, 'agrupacion': ?aval.agrupacion},
    'color': ?ficha.color,
  };

  /// Se dice una vez y sirve para todos los que votan en ese puesto.
  Future<void> ubicarPuesto(String campanaId, PuestoSinLocalidad puesto, String localidad) => _pedir(
    'PUT',
    '/api/campanas/$campanaId/validacion/puestos',
    cuerpo: {'municipio': puesto.municipio, 'puesto': puesto.puesto, 'localidad': localidad},
  );

  /// Los de la campaña que coinciden con lo que se sepa: basta con un dato.
  Future<List<LiderEncontrado>> buscarLider(
    String campanaId, {
    required String cedula,
    required String celular,
    required String nombre,
  }) async {
    final respuesta = await _pedir(
      'GET',
      '/api/campanas/$campanaId/lideres/directorio',
      parametros: {
        for (final (dato, valor) in [('cedula', cedula), ('celular', celular), ('nombre', nombre)])
          if (valor.trim().isNotEmpty) dato: valor.trim(),
      },
    );
    return _lista(respuesta).map(LiderEncontrado.deJson).toList();
  }

  /// Devuelve el id del nuevo. Con [padreId] es un sublíder. Si se parece a uno que ya está, el backend responde con un
  /// conflicto, y solo lo crea con [esOtraPersona].
  Future<String> crearLider(
    String campanaId,
    String nombre, {
    required String cedula,
    required String celular,
    required String apodo,
    required bool esOtraPersona,
    String? padreId,
  }) async {
    final respuesta = await _pedir(
      'POST',
      '/api/campanas/$campanaId/lideres',
      cuerpo: {
        'nombre': nombre,
        'liderPadreId': ?padreId,
        'cedula': cedula,
        'celular': celular,
        'apodo': apodo,
        'esOtraPersona': esOtraPersona,
      },
    );
    return (respuesta as Map<String, dynamic>)['id'] as String;
  }

  /// Vacía, borra la que tenga.
  Future<void> anotarCedula(String campanaId, String liderId, String cedula) =>
      _pedir('PUT', '/api/campanas/$campanaId/lideres/$liderId/cedula', cuerpo: {'cedula': cedula});

  /// Vacíos, borran lo que haya.
  Future<void> anotarContacto(String campanaId, String liderId, {required String celular, required String apodo}) =>
      _pedir('PUT', '/api/campanas/$campanaId/lideres/$liderId/contacto', cuerpo: {'celular': celular, 'apodo': apodo});

  /// Líderes de campañas distintas que podrían ser la misma persona. Es interna, como las alertas.
  Future<List<PosibleMismo>> porAclarar() async =>
      _lista(await _pedir('GET', '/api/identidades/por-aclarar')).map(PosibleMismo.deJson).toList();

  Future<void> unirLideres(String uno, String otro) =>
      _pedir('POST', '/api/identidades/union', cuerpo: {'unLiderId': uno, 'otroLiderId': otro});

  Future<void> distinguirLideres(String uno, String otro) =>
      _pedir('POST', '/api/identidades/distincion', cuerpo: {'unLiderId': uno, 'otroLiderId': otro});

  Future<void> separarLider(String liderId) =>
      _pedir('POST', '/api/identidades/separacion', cuerpo: {'liderId': liderId});

  /// Las que faltan por atender, primero las más graves. Son internas: no se le muestran a un candidato.
  Future<List<Alerta>> alertas() async => _lista(await _pedir('GET', '/api/alertas')).map(Alerta.deJson).toList();

  Future<List<PersonaEnComun>> personasEnComun(Alerta alerta) async =>
      _lista(await _pedir('GET', '${_ruta(alerta)}/personas')).map(PersonaEnComun.deJson).toList();

  Future<void> atenderAlerta(Alerta alerta, String nota) =>
      _pedir('POST', '${_ruta(alerta)}/atencion', cuerpo: {'nota': nota});

  static String _ruta(Alerta alerta) => '/api/alertas/${alerta.una.liderId}/${alerta.otra.liderId}';

  Future<void> crearGrupo(String campanaId, String nombre) =>
      _pedir('POST', '/api/campanas/$campanaId/grupos', cuerpo: {'nombre': nombre});

  /// Sin [grupoId], lo saca del que tenga.
  Future<void> cambiarDeGrupo(String campanaId, String liderId, String? grupoId) {
    final ruta = '/api/campanas/$campanaId/lideres/$liderId/grupo';
    return grupoId == null ? _pedir('DELETE', ruta) : _pedir('PUT', ruta, cuerpo: {'grupoId': grupoId});
  }

  Future<Estructura> estructura(String campanaId) async {
    final raiz = '/api/campanas/$campanaId';
    // Las tres consultas salen al tiempo: se espera lo que tarde la más lenta, no la suma.
    final [lideres, resumenLideres, resumenGrupos] = await Future.wait([
      _pedir('GET', '$raiz/lideres'),
      _pedir('GET', '$raiz/resumen'),
      _pedir('GET', '$raiz/grupos/resumen'),
    ]);
    return Estructura.armar(
      lideres: _lista(lideres),
      resumenLideres: _lista(resumenLideres),
      resumenGrupos: _lista(resumenGrupos),
    );
  }

  Future<List<Apoyo>> apoyos(String campanaId, FiltroApoyos filtro, {int pagina = 0}) async {
    final respuesta = await _pedir(
      'GET',
      '/api/campanas/$campanaId/apoyos',
      parametros: {...filtro.parametros, 'pagina': '$pagina', 'tamano': '$registrosPorPagina'},
    );
    return _lista(respuesta).map(Apoyo.deJson).toList();
  }

  /// Por qué no cuenta todo lo entregado. Con cientos de miles de registros puede tardar unos segundos.
  Future<Explicacion> explicacion(String campanaId, FiltroApoyos filtro) async {
    final respuesta = await _pedir('GET', '/api/campanas/$campanaId/explicacion', parametros: filtro.parametros);
    return Explicacion.deJson(respuesta as Map<String, dynamic>);
  }

  /// La calidad y el aprovechamiento de lo que entregaron, y dónde vota esa gente.
  Future<Medicion> medicion(String campanaId, FiltroApoyos filtro) async => Medicion.deJson(
    await _pedir('GET', '/api/campanas/$campanaId/calidad', parametros: filtro.parametros) as Map<String, dynamic>,
  );

  /// Los que tienen muchas fallas. Es interno: no se le muestra a un candidato.
  Future<List<PorReevaluar>> porReevaluar(String campanaId) async =>
      _lista(await _pedir('GET', '/api/campanas/$campanaId/por-reevaluar')).map(PorReevaluar.deJson).toList();

  Future<Apoyo> confirmar(
    String campanaId,
    String apoyoId, {
    required String cedula,
    required String nombre,
    required String celular,
    required String puestoReportado,
  }) async {
    final respuesta = await _pedir(
      'POST',
      '/api/campanas/$campanaId/apoyos/$apoyoId/confirmacion',
      cuerpo: {'cedula': cedula, 'nombre': nombre, 'celular': celular, 'puestoReportado': puestoReportado},
    );
    return Apoyo.deJson(respuesta as Map<String, dynamic>);
  }

  /// Para uno que ya estaba confirmado pero se leyó mal.
  Future<Apoyo> corregir(
    String campanaId,
    String apoyoId, {
    required String cedula,
    required String nombre,
    required String celular,
    required String puestoReportado,
  }) async {
    final respuesta = await _pedir(
      'POST',
      '/api/campanas/$campanaId/apoyos/$apoyoId/correccion',
      cuerpo: {'cedula': cedula, 'nombre': nombre, 'celular': celular, 'puestoReportado': puestoReportado},
    );
    return Apoyo.deJson(respuesta as Map<String, dynamic>);
  }

  Future<void> descartar(String campanaId, String apoyoId, {required String motivo}) =>
      _pedir('POST', '/api/campanas/$campanaId/apoyos/$apoyoId/descarte', cuerpo: {'motivo': motivo});

  /// La hoja dice [cedula], aunque ese número no pueda ser una cédula. Queda guardado así, y no cuenta.
  Future<Apoyo> marcarMalEscrita(String campanaId, String apoyoId, {required String cedula}) async {
    final respuesta = await _pedir(
      'POST',
      '/api/campanas/$campanaId/apoyos/$apoyoId/mal-escrita',
      cuerpo: {'cedula': cedula},
    );
    return Apoyo.deJson(respuesta as Map<String, dynamic>);
  }

  /// Del más reciente al más antiguo. Sin líder, los de toda la campaña.
  Future<List<Documento>> documentos(String campanaId, {String? liderId, int pagina = 0}) async {
    final respuesta = await _pedir(
      'GET',
      '/api/campanas/$campanaId/documentos',
      parametros: {'liderId': ?liderId, 'pagina': '$pagina', 'tamano': '$registrosPorPagina'},
    );
    return _lista(respuesta).map(Documento.deJson).toList();
  }

  Future<Documento> subirDocumento(
    String campanaId,
    String liderId, {
    required String nombre,
    required DateTime entregadoEl,
    required String recibidoPor,
    required Uint8List contenido,
  }) async {
    final respuesta = await _pedir(
      'POST',
      '/api/campanas/$campanaId/lideres/$liderId/documentos',
      parametros: {
        'nombre': nombre,
        'entregadoEl': entregadoEl.toIso8601String().substring(0, 10),
        if (recibidoPor.trim().isNotEmpty) 'recibidoPor': recibidoPor.trim(),
      },
      archivo: contenido,
    );
    return Documento.deJson(respuesta as Map<String, dynamic>);
  }

  Future<void> retirarDocumento(String campanaId, String documentoId, {required String motivo}) =>
      _pedir('POST', '/api/campanas/$campanaId/documentos/$documentoId/retiro', cuerpo: {'motivo': motivo});

  /// Las otras campañas a las que podría servirles el mismo listado.
  Future<List<CampanaParaAsignar>> campanasParaAsignar(String campanaId, String documentoId) async =>
      _lista(await _pedir('GET', '/api/campanas/$campanaId/documentos/$documentoId/campanas'))
          .map(CampanaParaAsignar.deJson)
          .toList();

  /// Si allá hay alguien parecido a los líderes del listado, el backend responde con un conflicto, y solo lo asigna con
  /// [esOtraPersona].
  Future<void> asignarDocumento(
    String campanaId,
    String documentoId,
    String destinoId, {
    required bool autorizado,
    required bool esOtraPersona,
  }) => _pedir(
    'POST',
    '/api/campanas/$campanaId/documentos/$documentoId/campanas/$destinoId',
    cuerpo: {'autorizado': autorizado, 'esOtraPersona': esOtraPersona},
  );

  /// La dirección para abrir el archivo en otra pestaña.
  Uri archivo(String campanaId, String documentoId) =>
      _base.resolveUri(Uri(path: '/api/campanas/$campanaId/documentos/$documentoId/archivo'));

  /// La dirección del reporte en PDF de lo que diga el filtro. También se abre en otra pestaña.
  Uri reporte(String campanaId, FiltroApoyos filtro) => _base.resolveUri(
    Uri(
      path: '/api/campanas/$campanaId/reporte',
      queryParameters: filtro.parametros.isEmpty ? null : filtro.parametros,
    ),
  );

  /// El de uso interno: la campaña, un grupo o un líder con su gente. [con] y [sin] dicen qué ramas se detallan,
  /// cada una por el id de quien la encabeza; vale para toda su gente, salvo que de alguno de adentro se diga otra cosa.
  Uri detallado(
    String campanaId, {
    String? liderId,
    String? grupoId,
    List<String> con = const [],
    List<String> sin = const [],
    bool todosUnoPorUno = false,
    Situacion? situacion,
  }) {
    final deQuien = liderId != null
        ? '/lideres/$liderId'
        : grupoId != null
        ? '/grupos/$grupoId'
        : '';
    return _base.resolveUri(
      Uri(
        path: '/api/campanas/$campanaId$deQuien/reporte/detallado',
        queryParameters: {
          'con': con,
          if (sin.isNotEmpty) 'sin': sin,
          if (todosUnoPorUno) 'todosUnoPorUno': 'true',
          'situacion': ?situacion?.codigo,
        },
      ),
    );
  }

  /// El que se le puede mostrar a un líder: lo que entregó él, sin nombrar a los demás.
  Uri reporteDeLider(String campanaId, String liderId) =>
      _base.resolveUri(Uri(path: '/api/campanas/$campanaId/lideres/$liderId/reporte'));

  Future<Object?> _pedir(
    String metodo,
    String ruta, {
    Map<String, String>? parametros,
    Map<String, dynamic>? cuerpo,
    Uint8List? archivo,
  }) async {
    final pedido = http.Request(metodo, _base.resolveUri(Uri(path: ruta, queryParameters: parametros)));
    if (cuerpo != null) {
      pedido.headers['Content-Type'] = 'application/json';
      pedido.body = jsonEncode(cuerpo);
    }
    if (archivo != null) {
      pedido.headers['Content-Type'] = 'application/octet-stream';
      pedido.bodyBytes = archivo;
    }
    if (_marca() case final marca? when metodo != 'GET') pedido.headers['X-XSRF-TOKEN'] = marca;
    final http.Response respuesta;
    try {
      respuesta = await http.Response.fromStream(await _cliente.send(pedido));
    } on http.ClientException {
      throw const ErrorDeApi('No se pudo conectar con el backend. Revisa que esté encendido e intenta otra vez.');
    }
    final json = _leer(respuesta);
    if (respuesta.statusCode >= 400) {
      // El backend explica sus reglas en "detail": ese texto ya está escrito para la persona.
      final faltaEntrar = respuesta.statusCode == 401;
      if (faltaEntrar && ruta != _sesion) alTerminarSesion?.call();
      final detalle = json is Map<String, dynamic> ? json['detail'] : null;
      throw ErrorDeApi(
        detalle is String ? detalle : 'El backend no pudo responder (error ${respuesta.statusCode}). Intenta otra vez.',
        esConflicto: respuesta.statusCode == 409,
        faltaEntrar: faltaEntrar,
      );
    }
    return json;
  }

  static Object? _leer(http.Response respuesta) {
    // 204: se guardó y no hay nada que devolver.
    if (respuesta.statusCode == 204) return null;
    try {
      return jsonDecode(utf8.decode(respuesta.bodyBytes));
    } on FormatException {
      if (respuesta.statusCode >= 400) return null;
      throw const ErrorDeApi('La respuesta no vino del backend. Revisa que esté encendido en el puerto 8090.');
    }
  }

  static List<Map<String, dynamic>> _lista(Object? json) => (json as List).cast<Map<String, dynamic>>();
}
