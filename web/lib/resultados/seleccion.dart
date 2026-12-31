import '../datos/api.dart';
import '../datos/modelos.dart';

/// Si de un líder se mira solo lo que entregó él, o también lo de toda su gente.
enum Vista { individual, grupal }

/// Qué se está mirando: toda la campaña, un grupo o un líder. Viaja en la dirección de la página.
class Seleccion {
  const Seleccion.campana() : liderId = null, grupoId = null, vista = Vista.grupal;
  const Seleccion.grupo(String this.grupoId) : liderId = null, vista = Vista.grupal;
  const Seleccion.lider(String this.liderId, {this.vista = Vista.grupal}) : grupoId = null;

  factory Seleccion.deParametros(Map<String, String> parametros) {
    if (parametros['lider'] case final lider?) {
      return Seleccion.lider(lider, vista: parametros['vista'] == 'individual' ? Vista.individual : Vista.grupal);
    }
    if (parametros['grupo'] case final grupo?) return Seleccion.grupo(grupo);
    return const Seleccion.campana();
  }

  final String? liderId;
  final String? grupoId;
  final Vista vista;

  bool get esCampana => liderId == null && grupoId == null;

  /// Con [situacion] se ven solo los registros que quedaron así, y con [zona], solo los que votan ahí.
  String ruta(String campanaId, String seccion, {Situacion? situacion, Zona? zona}) {
    final parametros = {
      'lider': ?liderId,
      'grupo': ?grupoId,
      if (liderId != null && vista == Vista.individual) 'vista': 'individual',
      'situacion': ?situacion?.codigo,
      ...?zona?.parametros,
    };
    return Uri(
      path: '/campanas/$campanaId/$seccion',
      queryParameters: parametros.isEmpty ? null : parametros,
    ).toString();
  }

  FiltroApoyos filtro({Situacion? situacion, Zona? zona}) => FiltroApoyos(
    liderId: liderId,
    conSublideres: liderId != null && vista == Vista.grupal,
    grupoId: grupoId,
    situacion: situacion,
    zona: zona,
  );

  /// Si lo que entregó ese líder es parte de lo que se está mirando.
  bool incluye(Estructura estructura, String id) {
    if (esCampana || id == liderId) return true;
    final lider = estructura.porId[id];
    if (lider == null || vista == Vista.individual) return false;
    final encima = estructura.encimaDe(lider);
    if (grupoId != null) return (encima.firstOrNull ?? lider).grupoId == grupoId;
    return encima.any((l) => l.id == liderId);
  }

  /// `null` si en esta campaña no existe lo que se eligió.
  Totales? totales(Estructura estructura) {
    if (liderId case final id?) {
      final lider = estructura.porId[id];
      return vista == Vista.individual ? lider?.propio : lider?.conSublideres;
    }
    if (grupoId case final id?) return estructura.grupo(id)?.totales;
    return estructura.totales;
  }

  @override
  bool operator ==(Object other) =>
      other is Seleccion && other.liderId == liderId && other.grupoId == grupoId && other.vista == vista;

  @override
  int get hashCode => Object.hash(liderId, grupoId, vista);
}
