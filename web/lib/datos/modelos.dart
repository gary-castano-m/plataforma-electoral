/// Lo que responde el backend, con nombres y tipos de Dart.
library;

enum EstadoCampana { activa, suspendida, cerrada }

enum Cargo {
  edil('Edil'),
  concejo('Concejo'),
  alcaldia('Alcaldía'),
  asamblea('Asamblea'),
  gobernacion('Gobernación');

  const Cargo(this.nombre);

  final String nombre;

  /// La asamblea y la gobernación son de todo el departamento.
  bool get pideMunicipio => this != asamblea && this != gobernacion;

  /// El de una campaña llamada, por ejemplo, "Edil - Eva Gil". `null` si el nombre no empieza por un cargo.
  static Cargo? delNombre(String campana) =>
      values.where((c) => campana.toLowerCase().startsWith(c.nombre.toLowerCase())).firstOrNull;
}

/// A qué cargo aspira la campaña y dónde. Quien vote en otra parte no cuenta.
class Territorio {
  const Territorio({required this.cargo, required this.departamento, this.municipio, this.localidad});

  factory Territorio.deJson(Map<String, dynamic> json) => Territorio(
    cargo: Cargo.values.byName((json['cargo'] as String).toLowerCase()),
    departamento: json['departamento'] as String,
    municipio: json['municipio'] as String?,
    localidad: json['localidad'] as String?,
  );

  final Cargo cargo;
  final String departamento;
  final String? municipio;
  final String? localidad;

  /// "Edil: De la Virgen, Cartagena, Bolívar"
  String get enPalabras => '${cargo.nombre}: ${[?localidad, ?municipio, departamento].join(', ')}';
}

/// Un partido o movimiento que puede avalar candidatos.
class Partido {
  const Partido({required this.codigo, required this.nombre, this.color, this.nota});

  factory Partido.deJson(Map<String, dynamic> json) => Partido(
    codigo: json['codigo'] as String,
    nombre: json['nombre'] as String,
    color: json['color'] as String?,
    nota: json['nota'] as String?,
  );

  final String codigo;
  final String nombre;

  /// Como "#017C3D". `null` si no se conoce, y entonces la campaña queda neutra.
  final String? color;

  /// Algo que conviene saber antes de escogerlo.
  final String? nota;
}

enum TipoAval { partido, coalicion, firmas }

/// Quién respalda al candidato: un partido, una coalición o un grupo que recogió firmas.
class Aval {
  const Aval({required this.tipo, this.partido, this.agrupacion});

  factory Aval.deJson(Map<String, dynamic> json) => Aval(
    tipo: TipoAval.values.byName((json['tipo'] as String).toLowerCase()),
    partido: switch (json['partido']) {
      final Map<String, dynamic> partido => Partido.deJson(partido),
      _ => null,
    },
    agrupacion: json['agrupacion'] as String?,
  );

  final TipoAval tipo;
  final Partido? partido;

  /// El nombre de la coalición o del grupo.
  final String? agrupacion;

  String get enPalabras => switch (tipo) {
    TipoAval.partido => partido!.nombre,
    TipoAval.coalicion => 'Coalición $agrupacion',
    TipoAval.firmas => '$agrupacion (por firmas)',
  };
}

/// Lo que se le pregunta a un candidato para armar su campaña.
class Ficha {
  const Ficha({required this.candidato, required this.territorio, this.aval, this.color});

  final String candidato;
  final Territorio territorio;

  /// `null` si todavía no se sabe.
  final Aval? aval;

  /// `null` para usar el del partido.
  final String? color;
}

class Campana {
  const Campana({
    required this.id,
    required this.nombre,
    required this.estado,
    this.candidato,
    this.territorio,
    this.aval,
    this.colorElegido,
  });

  factory Campana.deJson(Map<String, dynamic> json) => Campana(
    id: json['id'] as String,
    nombre: json['nombre'] as String,
    estado: EstadoCampana.values.byName((json['estado'] as String).toLowerCase()),
    territorio: switch (json['territorio']) {
      final Map<String, dynamic> territorio => Territorio.deJson(territorio),
      _ => null,
    },
    candidato: json['candidato'] as String?,
    aval: switch (json['aval']) {
      final Map<String, dynamic> aval => Aval.deJson(aval),
      _ => null,
    },
    colorElegido: json['color'] as String?,
  );

  final String id;
  final String nombre;
  final EstadoCampana estado;

  /// `null` si la campaña se creó solo con un nombre.
  final String? candidato;
  final Aval? aval;

  /// El que se escogió a mano, si no se quiso el del partido.
  final String? colorElegido;

  /// El de la interfaz. `null` si no hay, y entonces queda neutra.
  String? get color => colorElegido ?? aval?.partido?.color;

  /// `null` mientras no se haya dicho. Sin él no se puede validar.
  final Territorio? territorio;

  bool get recibeCambios => estado == EstadoCampana.activa;
}

/// Cómo quedó un registro después de compararlo con los demás. El backend la calcula; aquí solo se muestra.
enum Situacion {
  validado('VALIDADO'),
  sinValidar('SIN_VALIDAR'),
  repetidoPrimero('REPETIDO_PRIMERO'),
  repetidoDespues('REPETIDO_DESPUES'),
  duplicadoPropio('DUPLICADO_PROPIO'),
  porRevisar('POR_REVISAR'),
  malEscrita('MAL_ESCRITA'),
  fueraDelCenso('FUERA_DEL_CENSO'),
  fueraDelTerritorio('FUERA_DEL_TERRITORIO'),
  descartado('DESCARTADO'),

  /// Una que el backend agregó y esta versión de la web todavía no conoce.
  desconocida('');

  const Situacion(this.codigo);

  factory Situacion.deCodigo(String codigo) => values.firstWhere((s) => s.codigo == codigo, orElse: () => desconocida);

  /// La que viene en la dirección de la página. `null` si no viene o si no existe.
  static Situacion? deParametro(String? codigo) =>
      values.where((s) => s != desconocida && s.codigo == codigo).firstOrNull;

  final String codigo;
}

/// Por qué no cuenta todo lo que se entregó.
class Explicacion {
  const Explicacion({required this.restas, required this.archivosRepetidos});

  factory Explicacion.deJson(Map<String, dynamic> json) => Explicacion(
    restas: [for (final resta in json['restas'] as List) Resta.deJson(resta as Map<String, dynamic>)],
    archivosRepetidos: (json['archivosRepetidos'] as List).cast<String>(),
  );

  final List<Resta> restas;

  /// Una frase por cada archivo que no se leyó por ser idéntico a otro. Lo que traía no está en lo entregado.
  final List<String> archivosRepetidos;
}

/// Por qué se restaron algunos registros. La cuenta y las frases vienen escritas del backend.
class Resta {
  const Resta({required this.motivo, required this.cantidad, required this.explicacion, required this.detalle});

  factory Resta.deJson(Map<String, dynamic> json) => Resta(
    motivo: json['motivo'] as String,
    cantidad: json['cantidad'] as int,
    explicacion: json['explicacion'] as String,
    detalle: (json['detalle'] as List).cast<String>(),
  );

  final String motivo;
  final int cantidad;
  final String explicacion;

  /// Una frase por cada hoja, líder o motivo. Vacía si no hay más que decir.
  final List<String> detalle;

  /// En qué renglón de la cuenta va. Dos motivos pueden ir en el mismo: un duplicado puede venir en una hoja
  /// repetida o suelto en una hoja nueva.
  Situacion get situacion => switch (motivo) {
    'HOJA_REPETIDA' || 'REGISTRO_REPETIDO' => Situacion.duplicadoPropio,
    'OTRO_LIDER_LO_ENTREGO_ANTES' => Situacion.repetidoDespues,
    'POR_REVISAR' => Situacion.porRevisar,
    'CEDULA_MAL_ESCRITA' => Situacion.malEscrita,
    'FUERA_DEL_CENSO' => Situacion.fueraDelCenso,
    'FUERA_DEL_TERRITORIO' => Situacion.fueraDelTerritorio,
    'DESCARTADO' => Situacion.descartado,
    _ => Situacion.desconocida,
  };
}

/// Cuántos registros hay en cada situación.
class Totales {
  const Totales({
    this.validados = 0,
    this.sinValidar = 0,
    this.repetidosPrimero = 0,
    this.repetidosDespues = 0,
    this.duplicados = 0,
    this.porRevisar = 0,
    this.malEscritos = 0,
    this.fueraDelCenso = 0,
    this.fueraDelTerritorio = 0,
    this.descartados = 0,
    this.porComprobar = 0,
  });

  factory Totales.deJson(Map<String, dynamic> json) {
    // Si el backend es anterior a alguna situación, ese dato no viene y vale cero.
    int cantidad(String nombre) => (json[nombre] as Map<String, dynamic>?)?['cantidad'] as int? ?? 0;
    return Totales(
      validados: cantidad('validados'),
      sinValidar: cantidad('sinValidar'),
      repetidosPrimero: cantidad('repetidosPrimero'),
      repetidosDespues: cantidad('repetidosDespues'),
      duplicados: cantidad('duplicados'),
      porRevisar: cantidad('porRevisar'),
      malEscritos: cantidad('malEscritos'),
      fueraDelCenso: cantidad('fueraDelCenso'),
      fueraDelTerritorio: cantidad('fueraDelTerritorio'),
      descartados: cantidad('descartados'),
      // Si no viene, mejor decir que falta comprobarlos que dar por bueno lo que no se sabe.
      porComprobar: json.containsKey('porComprobar')
          ? cantidad('porComprobar')
          : cantidad('sinValidar') + cantidad('repetidosPrimero'),
    );
  }

  /// Los que no se repiten y votan en el territorio de la campaña.
  final int validados;
  final int sinValidar;
  final int repetidosPrimero;
  final int repetidosDespues;
  final int duplicados;
  final int porRevisar;

  /// Los que en la hoja tienen un número que no puede ser una cédula.
  final int malEscritos;

  /// Los que la Registraduría no encontró.
  final int fueraDelCenso;

  /// Los que votan donde el candidato no aspira.
  final int fueraDelTerritorio;
  final int descartados;

  /// De los que cuentan, los que todavía no se sabe si votan en el territorio de la campaña.
  final int porComprobar;

  int get entregados =>
      cuentan +
      repetidosDespues +
      duplicados +
      porRevisar +
      malEscritos +
      fueraDelCenso +
      fueraDelTerritorio +
      descartados;

  /// Una persona repetida solo cuenta en el listado de quien la entregó primero.
  int get cuentan => validados + sinValidar + repetidosPrimero;

  int de(Situacion situacion) => switch (situacion) {
    Situacion.validado => validados,
    Situacion.sinValidar => sinValidar,
    Situacion.repetidoPrimero => repetidosPrimero,
    Situacion.repetidoDespues => repetidosDespues,
    Situacion.duplicadoPropio => duplicados,
    Situacion.porRevisar => porRevisar,
    Situacion.malEscrita => malEscritos,
    Situacion.fueraDelCenso => fueraDelCenso,
    Situacion.fueraDelTerritorio => fueraDelTerritorio,
    Situacion.descartado => descartados,
    Situacion.desconocida => 0,
  };

  /// De los que cuentan, los que ya se sabe que votan en el territorio de la campaña.
  int get sirven => cuentan - porComprobar;

  /// Los que todavía pueden llegar a servir: falta consultarlos, decir en qué localidad votan o revisarlos.
  int get faltan => porComprobar + porRevisar;

  /// De todo lo entregado, qué parte le sirve de verdad a esta campaña. `null` si no se sabe nada aún.
  ///
  /// Es la misma cuenta de los reportes (Totales, en el backend). Solo entra lo comprobado, así que mientras falten
  /// consultas el número únicamente puede subir.
  double? get aprovechamiento {
    final nadaComprobado = sirven + fueraDelCenso + fueraDelTerritorio == 0;
    return entregados == 0 || (nadaComprobado && faltan > 0) ? null : porcentaje(sirven);
  }

  /// Se conoce algo, pero falta gente por comprobar.
  bool get esParcial => aprovechamiento != null && faltan > 0;

  /// Qué parte de lo entregado es una cantidad, de 0 a 100.
  double porcentaje(int cantidad) => entregados == 0 ? 0 : cantidad * 100 / entregados;

  Totales operator +(Totales otros) => Totales(
    validados: validados + otros.validados,
    sinValidar: sinValidar + otros.sinValidar,
    repetidosPrimero: repetidosPrimero + otros.repetidosPrimero,
    repetidosDespues: repetidosDespues + otros.repetidosDespues,
    duplicados: duplicados + otros.duplicados,
    porRevisar: porRevisar + otros.porRevisar,
    malEscritos: malEscritos + otros.malEscritos,
    fueraDelCenso: fueraDelCenso + otros.fueraDelCenso,
    fueraDelTerritorio: fueraDelTerritorio + otros.fueraDelTerritorio,
    descartados: descartados + otros.descartados,
    porComprobar: porComprobar + otros.porComprobar,
  );
}

/// Un líder o sublíder con sus totales y con la gente que tiene debajo.
class Lider {
  Lider({
    required this.id,
    required this.nombre,
    required this.codigo,
    required this.cedula,
    required this.celular,
    required this.apodo,
    required this.padreId,
    required this.grupoId,
    required this.propio,
    required this.conSublideres,
  });

  final String id;
  final String nombre;

  /// Como "L-0042". `null` si el backend todavía no los usa.
  final String? codigo;

  /// Estos tres son opcionales: sirven para reconocerlo.
  final String? cedula;
  final String? celular;
  final String? apodo;
  final String? padreId;
  final String? grupoId;

  /// Lo que entregó directamente.
  final Totales propio;

  /// Lo propio más lo de todos los que tiene por debajo, en cualquier nivel.
  final Totales conSublideres;

  /// Los que dependen directamente de él. Cada uno trae los suyos.
  final List<Lider> sublideres = [];

  bool get tieneSublideres => sublideres.isNotEmpty;

  /// Cuántos tiene por debajo, contando todos los niveles.
  int get personasDebajo => sublideres.fold(0, (suma, s) => suma + 1 + s.personasDebajo);
}

class Grupo {
  const Grupo({
    required this.id,
    required this.nombre,
    required this.totales,
    required this.sublideres,
    required this.lideres,
  });

  final String id;
  final String nombre;
  final Totales totales;

  /// Los que encabeza el grupo.
  final List<Lider> lideres;

  /// Cuántos tienen esos líderes por debajo, en cualquier nivel.
  final int sublideres;
}

/// La campaña completa ya armada como árbol: grupos, líderes y sublíderes.
class Estructura {
  Estructura._({required this.grupos, required this.lideresSinGrupo, required this.porId});

  /// El backend entrega listas planas; aquí se cuelga a cada sublíder de quien tiene encima.
  factory Estructura.armar({
    required List<Map<String, dynamic>> lideres,
    required List<Map<String, dynamic>> resumenLideres,
    required List<Map<String, dynamic>> resumenGrupos,
  }) {
    final fichas = {for (final l in lideres) l['id'] as String: l};
    final porId = <String, Lider>{
      for (final r in resumenLideres)
        r['liderId'] as String: Lider(
          id: r['liderId'] as String,
          nombre: r['nombre'] as String,
          padreId: r['liderPadreId'] as String?,
          codigo: fichas[r['liderId']]?['codigo'] as String?,
          cedula: fichas[r['liderId']]?['cedula'] as String?,
          celular: fichas[r['liderId']]?['celular'] as String?,
          apodo: fichas[r['liderId']]?['apodo'] as String?,
          grupoId: fichas[r['liderId']]?['grupoId'] as String?,
          propio: Totales.deJson(r['propio'] as Map<String, dynamic>),
          conSublideres: Totales.deJson(r['conSublideres'] as Map<String, dynamic>),
        ),
    };
    final cabezas = <Lider>[];
    for (final lider in porId.values) {
      final padre = porId[lider.padreId];
      (padre == null ? cabezas : padre.sublideres).add(lider);
    }
    return Estructura._(
      porId: porId,
      grupos: [
        for (final g in resumenGrupos)
          Grupo(
            id: g['grupoId'] as String,
            nombre: g['nombre'] as String,
            totales: Totales.deJson(g['totales'] as Map<String, dynamic>),
            sublideres: g['sublideres'] as int,
            lideres: cabezas.where((l) => l.grupoId == g['grupoId']).toList(),
          ),
      ],
      lideresSinGrupo: cabezas.where((l) => l.grupoId == null).toList(),
    );
  }

  final List<Grupo> grupos;
  final List<Lider> lideresSinGrupo;
  final Map<String, Lider> porId;

  /// Los totales de toda la campaña.
  Totales get totales => porId.values.fold(const Totales(), (suma, l) => suma + l.propio);

  Grupo? grupo(String id) => grupos.where((g) => g.id == id).firstOrNull;

  /// Los que tiene por encima, desde la cabeza hasta el más cercano.
  List<Lider> encimaDe(Lider lider) {
    final padre = porId[lider.padreId];
    return padre == null ? [] : [...encimaDe(padre), padre];
  }
}

enum Origen {
  digitacion('Digitación'),
  archivo('Archivo'),
  foto('Foto'),
  voz('Voz');

  const Origen(this.nombre);

  final String nombre;
}

/// De dónde salió un registro, para poder buscarlo en el papel.
class Procedencia {
  const Procedencia({required this.entregadoEl, this.archivo, this.hoja, this.renglon});

  factory Procedencia.deJson(Map<String, dynamic> json) => Procedencia(
    entregadoEl: DateTime.parse(json['entregadoEl'] as String),
    archivo: json['archivo'] as String?,
    hoja: json['hoja'] as int?,
    renglon: json['renglon'] as int?,
  );

  /// El día en que lo entregó el líder. No tiene hora.
  final DateTime entregadoEl;

  /// `null` si se digitó sin decir de qué documento salió.
  final String? archivo;
  final int? hoja;
  final int? renglon;
}

/// Un puesto de votación del que falta decir en qué localidad queda. Solo pasa en campañas de edil.
class PuestoSinLocalidad {
  const PuestoSinLocalidad({required this.municipio, required this.puesto, required this.sugerida});

  static PuestoSinLocalidad? deCenso(Map<String, dynamic>? censo) => switch (censo) {
    {'faltaLocalidad': true, 'municipio': final String municipio, 'puesto': final String puesto} => PuestoSinLocalidad(
      municipio: municipio,
      puesto: puesto,
      sugerida: censo['localidadSugerida'] as String?,
    ),
    _ => null,
  };

  final String municipio;
  final String puesto;

  /// La que dice la lista de puestos, para que la persona solo confirme. `null` si no se sabe.
  final String? sugerida;
}

/// Una persona que un líder entregó.
class Apoyo {
  const Apoyo({
    required this.id,
    required this.entregadoPor,
    required this.cedula,
    required this.nombre,
    required this.celular,
    required this.puestoReportado,
    required this.cedulaLeida,
    required this.nombreLeido,
    required this.origen,
    required this.procedencia,
    required this.documentoId,
    required this.motivoRevision,
    required this.cedulaMalEscrita,
    required this.situacion,
    required this.advertencia,
    required this.puestoSinLocalidad,
  });

  factory Apoyo.deJson(Map<String, dynamic> json) => Apoyo(
    id: json['id'] as String,
    entregadoPor: json['entregadoPor'] as String,
    cedula: json['cedula'] as String?,
    nombre: json['nombre'] as String?,
    celular: json['celular'] as String?,
    puestoReportado: json['puestoReportado'] as String?,
    cedulaLeida: json['cedulaLeida'] as String,
    nombreLeido: json['nombreLeido'] as String,
    origen: Origen.values.byName((json['origen'] as String).toLowerCase()),
    procedencia: Procedencia.deJson(json['procedencia'] as Map<String, dynamic>),
    documentoId: json['documentoId'] as String?,
    motivoRevision: json['motivoRevision'] as String?,
    cedulaMalEscrita: json['cedulaMalEscrita'] as String?,
    situacion: Situacion.deCodigo(json['situacion'] as String),
    advertencia: json['advertencia'] as String?,
    puestoSinLocalidad: PuestoSinLocalidad.deCenso(json['censo'] as Map<String, dynamic>?),
  );

  final String id;
  final String entregadoPor;

  /// `null` si lo que se leyó no tiene forma de cédula.
  final String? cedula;

  /// `null` si no se alcanzó a leer.
  final String? nombre;
  final String? celular;
  final String? puestoReportado;

  /// Lo que llegó, sin tocar.
  final String cedulaLeida;
  final String nombreLeido;
  final Origen origen;
  final Procedencia procedencia;

  /// El documento subido del que se leyó. `null` si no salió de uno.
  final String? documentoId;

  /// Qué duda dejó la lectura, si quien leyó la explicó.
  final String? motivoRevision;

  /// El número imposible que está en la hoja.
  final String? cedulaMalEscrita;
  final Situacion situacion;

  /// La explicación que escribe el backend, por ejemplo con quién se repite.
  final String? advertencia;

  /// Donde vota, si falta decir la localidad para saber si cuenta.
  final PuestoSinLocalidad? puestoSinLocalidad;

  /// Los demás se resuelven en la pantalla de revisión, y lo descartado ya no cambia.
  bool get estaConfirmado => !const {
    Situacion.porRevisar,
    Situacion.malEscrita,
    Situacion.descartado,
    Situacion.desconocida,
  }.contains(situacion);
}

enum EstadoDocumento { porLeer, leido, repetido, retirado, desconocido }

/// Un archivo que entregó un líder.
class Documento {
  const Documento({
    required this.id,
    required this.liderId,
    required this.entregadoPor,
    required this.entregadoEl,
    required this.recibidoPor,
    required this.nombre,
    required this.tamano,
    required this.estado,
    required this.explicacion,
  });

  factory Documento.deJson(Map<String, dynamic> json) => Documento(
    id: json['id'] as String,
    liderId: json['liderId'] as String,
    entregadoPor: json['entregadoPor'] as String,
    entregadoEl: DateTime.parse(json['entregadoEl'] as String),
    recibidoPor: json['recibidoPor'] as String?,
    nombre: json['nombre'] as String,
    tamano: json['tamano'] as int,
    estado: switch (json['estado']) {
      'POR_LEER' => EstadoDocumento.porLeer,
      'LEIDO' => EstadoDocumento.leido,
      'REPETIDO' => EstadoDocumento.repetido,
      'RETIRADO' => EstadoDocumento.retirado,
      _ => EstadoDocumento.desconocido,
    },
    explicacion: json['explicacion'] as String,
  );

  final String id;
  final String liderId;
  final String entregadoPor;

  /// El día en que lo entregó el líder. No tiene hora.
  final DateTime entregadoEl;

  /// `null` si no se dijo.
  final String? recibidoPor;
  final String nombre;

  /// En bytes.
  final int tamano;
  final EstadoDocumento estado;
  final String explicacion;
}

enum TipoAlerta {
  mismoLider('MISMO_LIDER'),
  posibleMismoLider('POSIBLE_MISMO_LIDER'),
  personasEnComun('PERSONAS_EN_COMUN'),

  /// Una que el backend agregó y esta versión de la web todavía no conoce.
  desconocida('');

  const TipoAlerta(this.codigo);

  factory TipoAlerta.deCodigo(String codigo) => values.firstWhere((t) => t.codigo == codigo, orElse: () => desconocida);

  final String codigo;
}

/// Dos campañas para la misma elección que comparten un líder o a la misma gente.
class Alerta {
  const Alerta({
    required this.tipo,
    required this.una,
    required this.otra,
    required this.personasEnComun,
    required this.explicacion,
  });

  factory Alerta.deJson(Map<String, dynamic> json) => Alerta(
    tipo: TipoAlerta.deCodigo(json['tipo'] as String),
    una: Aparicion.deJson(json['una'] as Map<String, dynamic>),
    otra: Aparicion.deJson(json['otra'] as Map<String, dynamic>),
    personasEnComun: json['personasEnComun'] as int,
    explicacion: json['explicacion'] as String,
  );

  final TipoAlerta tipo;
  final Aparicion una;
  final Aparicion otra;
  final int personasEnComun;
  final String explicacion;
}

/// Un líder dentro de una de las dos campañas de una alerta.
class Aparicion {
  const Aparicion({required this.campanaId, required this.campana, required this.liderId, required this.nombre});

  factory Aparicion.deJson(Map<String, dynamic> json) => Aparicion(
    campanaId: json['campanaId'] as String,
    campana: json['campana'] as String,
    liderId: json['liderId'] as String,
    nombre: json['nombre'] as String,
  );

  final String campanaId;
  final String campana;
  final String liderId;
  final String nombre;
}

/// Alguien que entregaron los dos líderes, con el nombre que escribió cada uno.
class PersonaEnComun {
  const PersonaEnComun({required this.cedula, required this.unNombre, required this.otroNombre});

  factory PersonaEnComun.deJson(Map<String, dynamic> json) => PersonaEnComun(
    cedula: json['cedula'] as String,
    unNombre: json['unNombre'] as String?,
    otroNombre: json['otroNombre'] as String?,
  );

  final String cedula;
  final String? unNombre;
  final String? otroNombre;
}

/// Alguien del directorio de la campaña que coincide con lo que se buscó.
class LiderEncontrado {
  const LiderEncontrado({
    required this.id,
    required this.codigo,
    required this.nombre,
    required this.apodo,
    required this.trabajaPara,
    required this.explicacion,
  });

  factory LiderEncontrado.deJson(Map<String, dynamic> json) {
    final lider = json['lider'] as Map<String, dynamic>;
    return LiderEncontrado(
      id: lider['id'] as String,
      codigo: lider['codigo'] as String,
      nombre: lider['nombre'] as String,
      apodo: lider['apodo'] as String?,
      trabajaPara: json['trabajaPara'] as String?,
      explicacion: json['explicacion'] as String,
    );
  }

  final String id;
  final String codigo;
  final String nombre;
  final String? apodo;
  final String? trabajaPara;

  /// En qué coincide y cuánto ha entregado.
  final String explicacion;
}

/// Dos líderes de campañas distintas que podrían ser la misma persona.
class PosibleMismo {
  const PosibleMismo({required this.unLiderId, required this.otroLiderId, required this.pregunta});

  factory PosibleMismo.deJson(Map<String, dynamic> json) {
    String id(String lugar) => ((json[lugar] as Map<String, dynamic>)['lider'] as Map<String, dynamic>)['id'] as String;
    return PosibleMismo(unLiderId: id('uno'), otroLiderId: id('otro'), pregunta: json['pregunta'] as String);
  }

  final String unLiderId;
  final String otroLiderId;
  final String pregunta;
}

/// Lo que se puede hacer. Son los mismos del backend, que es quien los hace cumplir.
enum Permiso { ver, recibir, procesar, administrar }

enum Rol {
  asistente('ASISTENTE', 'Asistente administrativo', 'Trabaja contigo en las campañas que le asignes.'),
  asistenteDeCliente(
    'ASISTENTE_DE_CLIENTE',
    'Asistente del candidato',
    'Sube listados e inscribe líderes en su campaña. No borra ni valida.',
    deUnaSolaCampana: true,
  ),
  cliente('CLIENTE', 'Candidato', 'Solo mira los resultados de su campaña.', deUnaSolaCampana: true),
  administrador('ADMINISTRADOR', 'Administrador', 'Puede todo, en todas las campañas.');

  const Rol(this.codigo, this.nombre, this.explicacion, {this.deUnaSolaCampana = false});

  factory Rol.deCodigo(Object? codigo) => values.firstWhere((rol) => rol.codigo == codigo);

  final String codigo;
  final String nombre;
  final String explicacion;
  final bool deUnaSolaCampana;
}

/// Quien entró.
class UsuarioActual {
  const UsuarioActual({
    required this.nombre,
    required this.rol,
    required this.permisos,
    required this.debeCambiarClave,
  });

  factory UsuarioActual.deJson(Map<String, dynamic> json) => UsuarioActual(
    nombre: json['nombre'] as String,
    rol: Rol.deCodigo(json['rol']),
    permisos: {for (final p in json['permisos'] as List) Permiso.values.byName((p as String).toLowerCase())},
    debeCambiarClave: json['debeCambiarClave'] as bool,
  );

  final String nombre;
  final Rol rol;
  final Set<Permiso> permisos;

  /// Entró con una temporal: no puede hacer nada más hasta escoger la suya.
  final bool debeCambiarClave;
}

/// Uno de los que pueden entrar, como lo ve el administrador.
class Usuario {
  const Usuario({
    required this.id,
    required this.usuario,
    required this.nombre,
    required this.rol,
    required this.campanas,
    required this.activo,
    this.ultimaEntradaEn,
  });

  factory Usuario.deJson(Map<String, dynamic> json) => Usuario(
    id: json['id'] as String,
    usuario: json['usuario'] as String,
    nombre: json['nombre'] as String,
    rol: Rol.deCodigo(json['rol']),
    campanas: {...(json['campanas'] as List).cast<String>()},
    activo: json['activo'] as bool,
    ultimaEntradaEn: DateTime.tryParse(json['ultimaEntradaEn'] as String? ?? '')?.toLocal(),
  );

  final String id;

  /// Con lo que entra: "marta.perez".
  final String usuario;
  final String nombre;
  final Rol rol;

  /// Los id de las campañas a las que llega. Vacío en el administrador, que llega a todas.
  final Set<String> campanas;
  final bool activo;

  /// `null` si nunca ha entrado.
  final DateTime? ultimaEntradaEn;
}

typedef DatosDeUsuario = ({String usuario, String nombre, Rol rol, Set<String> campanas});

/// Un usuario con la contraseña temporal que se le acaba de dar.
typedef ClaveEntregada = ({Usuario usuario, String clave});

/// Algo que hizo un usuario.
class Actividad {
  const Actividad({required this.accion, required this.ocurrioEn, this.campana});

  factory Actividad.deJson(Map<String, dynamic> json) => Actividad(
    accion: json['accion'] as String,
    ocurrioEn: DateTime.parse(json['ocurrioEn'] as String).toLocal(),
    campana: json['campana'] as String?,
  );

  final String accion;
  final DateTime ocurrioEn;
  final String? campana;
}

/// Un lugar donde se vota: un municipio, una de sus localidades o un puesto. Viaja en la dirección de la página.
class Zona {
  const Zona({
    required this.departamento,
    required this.municipio,
    this.localidad,
    this.sinLocalidad = false,
    this.puesto,
  });

  /// `null` si la dirección no dice ninguna.
  static Zona? deParametros(Map<String, String> parametros) => switch (parametros) {
    {'departamento': final departamento, 'municipio': final municipio} => Zona(
      departamento: departamento,
      municipio: municipio,
      localidad: parametros['localidad'],
      sinLocalidad: parametros['sinLocalidad'] == 'true',
      puesto: parametros['puesto'],
    ),
    _ => null,
  };

  final String departamento;
  final String municipio;
  final String? localidad;

  /// Los puestos del municipio de los que no se sabe la localidad.
  final bool sinLocalidad;
  final String? puesto;

  Map<String, String> get parametros => {
    'departamento': departamento,
    'municipio': municipio,
    'localidad': ?localidad,
    if (sinLocalidad) 'sinLocalidad': 'true',
    'puesto': ?puesto,
  };

  String get nombre => [
    ?puesto,
    ?localidad,
    if (sinLocalidad && puesto == null) 'Localidad sin decir',
    '$municipio ($departamento)',
  ].join(', ');

  bool contiene(VotosEnPuesto votos) =>
      votos.departamento == departamento &&
      votos.municipio == municipio &&
      (localidad == null || votos.localidad == localidad) &&
      (!sinLocalidad || votos.localidad == null) &&
      (puesto == null || votos.puesto == puesto);

  @override
  bool operator ==(Object other) =>
      other is Zona &&
      other.departamento == departamento &&
      other.municipio == municipio &&
      other.localidad == localidad &&
      other.sinLocalidad == sinLocalidad &&
      other.puesto == puesto;

  @override
  int get hashCode => Object.hash(departamento, municipio, localidad, sinLocalidad, puesto);
}

/// Cuánta gente vota en un puesto, según la Registraduría.
class VotosEnPuesto {
  const VotosEnPuesto({
    required this.departamento,
    required this.municipio,
    required this.localidad,
    required this.segunLaLista,
    required this.puesto,
    required this.personas,
    required this.cuentan,
    required this.registros,
  });

  factory VotosEnPuesto.deJson(Map<String, dynamic> json) => VotosEnPuesto(
    departamento: json['departamento'] as String,
    municipio: json['municipio'] as String,
    localidad: json['localidad'] as String?,
    segunLaLista: json['segunLaLista'] as bool,
    puesto: json['puesto'] as String,
    personas: json['personas'] as int,
    cuentan: json['cuentan'] as int,
    registros: json['registros'] as int,
  );

  final String departamento;
  final String municipio;

  /// `null` si no se sabe.
  final String? localidad;

  /// La localidad sale de la lista de puestos y nadie la ha confirmado.
  final bool segunLaLista;
  final String puesto;

  /// Cada una, una sola vez.
  final int personas;
  final int cuentan;

  /// Todos, también los repetidos: los que salen en el listado al filtrar por aquí.
  final int registros;
}

/// Un porcentaje con su explicación. Es `null` mientras no se pueda saber.
class Medida {
  const Medida({required this.porcentaje, required this.explicacion});

  factory Medida.deJson(Map<String, dynamic> json) =>
      Medida(porcentaje: (json['porcentaje'] as num?)?.toDouble(), explicacion: json['explicacion'] as String);

  final double? porcentaje;
  final String explicacion;
}

/// Qué tan correcto es lo que entregaron y dónde vota esa gente.
class Medicion {
  const Medicion({
    required this.calidad,
    required this.estimada,
    required this.repetidosConOtros,
    required this.entregas,
    required this.puestos,
  });

  factory Medicion.deJson(Map<String, dynamic> json) => Medicion(
    calidad: Medida.deJson(json['calidad'] as Map<String, dynamic>),
    estimada: json['estimada'] as bool,
    repetidosConOtros: json['repetidosConOtros'] as int,
    entregas: [
      for (final entrega in (json['entregas'] as List).cast<Map<String, dynamic>>())
        (
          entregadoEl: DateTime.parse(entrega['entregadoEl'] as String),
          calidad: Medida.deJson(entrega['calidad'] as Map<String, dynamic>),
        ),
    ],
    puestos: [for (final puesto in json['puestos'] as List) VotosEnPuesto.deJson(puesto as Map<String, dynamic>)],
  );

  /// Del líder: si los registros están bien, voten donde voten.
  final Medida calidad;

  /// Faltan consultas: el número puede cambiar.
  final bool estimada;

  final int repetidosConOtros;

  /// De la más antigua a la más reciente.
  final List<({DateTime entregadoEl, Medida calidad})> entregas;
  final List<VotosEnPuesto> puestos;
}

/// Alguien con muchas fallas en lo que entregó él mismo. Es una propuesta: decide una persona.
class PorReevaluar {
  const PorReevaluar({required this.liderId, required this.nombre, required this.calidad, required this.motivo});

  factory PorReevaluar.deJson(Map<String, dynamic> json) => PorReevaluar(
    liderId: json['liderId'] as String,
    nombre: json['nombre'] as String,
    calidad: (json['calidad'] as num).toDouble(),
    motivo: json['motivo'] as String,
  );

  final String liderId;
  final String nombre;
  final double calidad;
  final String motivo;
}

/// Otra campaña de quien pregunta, y si se le puede asignar un listado.
class CampanaParaAsignar {
  const CampanaParaAsignar({
    required this.campanaId,
    required this.nombre,
    required this.sePuede,
    required this.explicacion,
  });

  factory CampanaParaAsignar.deJson(Map<String, dynamic> json) => CampanaParaAsignar(
    campanaId: json['campanaId'] as String,
    nombre: json['nombre'] as String,
    sePuede: const {'SE_PUEDE', 'FALTAN_REGISTROS'}.contains(json['estado']),
    explicacion: json['explicacion'] as String?,
  );

  final String campanaId;
  final String nombre;
  final bool sePuede;

  /// `null` si no hay nada que aclarar.
  final String? explicacion;
}
