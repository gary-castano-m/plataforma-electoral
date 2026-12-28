import 'package:material_ui/material_ui.dart';

import '../campanas/ficha_de_campana.dart';
import '../comun/pedir_nombre.dart';
import '../datos/api.dart';
import '../datos/modelos.dart';
import 'seleccion.dart';

/// Lo que se puede hacer según lo que se está mirando: en la campaña, cambiar su ficha y agregar líderes y grupos;
/// en un grupo, agregar líderes; en un líder, agregar sublíderes, anotar su cédula y cambiarlo de grupo.
class Acciones extends StatelessWidget {
  const Acciones({
    required this.api,
    required this.campana,
    required this.estructura,
    required this.seleccion,
    required this.alCambiar,
    this.soloFicha = false,
    super.key,
  });

  final Api api;
  final Campana campana;
  final Estructura estructura;
  final Seleccion seleccion;
  final VoidCallback alCambiar;

  /// Al presentar solo se puede cambiar la ficha, para mostrarle al candidato cómo queda con su cargo y su partido.
  final bool soloFicha;

  String get campanaId => campana.id;

  @override
  Widget build(BuildContext context) {
    final lider = estructura.porId[seleccion.liderId];
    final grupo = estructura.grupo(seleccion.grupoId ?? '');
    final ficha = _boton(
      Icons.assignment_ind_outlined,
      campana.candidato == null ? 'Completar la ficha del candidato' : 'Cambiar la ficha del candidato',
      () => _cambiarFicha(context),
    );
    if (soloFicha) return Wrap(children: [ficha]);
    return Wrap(
      spacing: 12,
      runSpacing: 8,
      children: [
        if (lider != null)
          _boton(Icons.person_add_alt, 'Agregar sublíder', () => _agregarLider(context, padre: lider))
        else
          _boton(Icons.person_add_alt, 'Agregar líder', () => _agregarLider(context, grupo: grupo)),
        if (seleccion.esCampana) _boton(Icons.group_add_outlined, 'Nuevo grupo', () => _agregarGrupo(context)),
        if (seleccion.esCampana) ficha,
        if (lider != null)
          _boton(
            Icons.badge_outlined,
            lider.cedula == null ? 'Anotar su cédula' : 'Cambiar su cédula',
            () => _anotarCedula(context, lider),
          ),
        // Un sublíder está en el grupo de su líder, así que el suyo no se elige.
        if (lider != null && lider.padreId == null && estructura.grupos.isNotEmpty)
          _boton(Icons.drive_file_move_outline, 'Cambiar de grupo', () => _cambiarDeGrupo(context, lider)),
      ],
    );
  }

  Widget _boton(IconData icono, String texto, VoidCallback alTocar) =>
      OutlinedButton.icon(onPressed: alTocar, icon: Icon(icono, size: 18), label: Text(texto));

  Future<void> _agregarLider(BuildContext context, {Lider? padre, Grupo? grupo}) async {
    final mensajes = ScaffoldMessenger.of(context);
    final mensaje = await pedirNombre(
      context,
      titulo: switch ((padre, grupo)) {
        (final padre?, _) => 'Nuevo sublíder de ${padre.nombre}',
        (_, final grupo?) => 'Nuevo líder de ${grupo.nombre}',
        _ => 'Nuevo líder',
      },
      accion: 'Agregar',
      advertencia: _siYaExiste,
      guardar: (nombre) async {
        final id = await api.crearLider(campanaId, nombre, padreId: padre?.id);
        if (grupo == null) return 'Se agregó a ${nombre.trim()}.';
        try {
          await api.cambiarDeGrupo(campanaId, id, grupo.id);
          return 'Se agregó a ${nombre.trim()} en ${grupo.nombre}.';
        } on ErrorDeApi catch (error) {
          // El líder ya existe: pedir el nombre otra vez lo crearía dos veces.
          return 'Se agregó a ${nombre.trim()}, pero no entró al grupo. ${error.mensaje}';
        }
      },
    );
    if (mensaje != null) _avisar(mensajes, mensaje);
  }

  Future<void> _agregarGrupo(BuildContext context) async {
    final mensajes = ScaffoldMessenger.of(context);
    final mensaje = await pedirNombre(
      context,
      titulo: 'Nuevo grupo',
      detalle: 'Un nombre que reúne a varios líderes, como "Nueva Generación". Sus resultados se ven sumados.',
      accion: 'Crear',
      guardar: (nombre) async {
        await api.crearGrupo(campanaId, nombre);
        return 'Se creó el grupo ${nombre.trim()}.';
      },
    );
    if (mensaje != null) _avisar(mensajes, mensaje);
  }

  Future<void> _anotarCedula(BuildContext context, Lider lider) async {
    final mensajes = ScaffoldMessenger.of(context);
    final mensaje = await pedirNombre(
      context,
      titulo: 'Cédula de ${lider.nombre}',
      detalle:
          'Es opcional. Sirve para saber si es la misma persona que un líder de otra campaña, o si solo se llaman '
          'igual.',
      etiqueta: 'Cédula',
      inicial: lider.cedula ?? '',
      opcional: true,
      accion: 'Guardar',
      guardar: (cedula) async {
        await api.anotarCedula(campanaId, lider.id, cedula);
        return cedula.trim().isEmpty
            ? 'Se borró la cédula de ${lider.nombre}.'
            : 'Se anotó la cédula de ${lider.nombre}.';
      },
    );
    if (mensaje != null) _avisar(mensajes, mensaje);
  }

  Future<void> _cambiarFicha(BuildContext context) async {
    final mensajes = ScaffoldMessenger.of(context);
    final guardada = await pedirFicha(context, api, campana: campana);
    if (guardada != null) _avisar(mensajes, 'Se guardó la ficha de ${guardada.candidato}.');
  }

  Future<void> _cambiarDeGrupo(BuildContext context, Lider lider) async {
    final mensajes = ScaffoldMessenger.of(context);
    // Va en un registro para distinguir "sin grupo" de "canceló".
    final elegido = await showDialog<({Grupo? grupo})>(
      context: context,
      builder: (dialogo) => SimpleDialog(
        title: Text('¿En qué grupo va ${lider.nombre}?'),
        children: [
          for (final grupo in [...estructura.grupos, null])
            ListTile(
              contentPadding: const EdgeInsets.symmetric(horizontal: 24),
              title: Text(grupo?.nombre ?? 'Sin grupo'),
              trailing: grupo?.id == lider.grupoId ? const Icon(Icons.check, semanticLabel: 'Está aquí') : null,
              onTap: () => Navigator.pop(dialogo, (grupo: grupo)),
            ),
        ],
      ),
    );
    if (elegido == null || elegido.grupo?.id == lider.grupoId) return;
    try {
      await api.cambiarDeGrupo(campanaId, lider.id, elegido.grupo?.id);
      _avisar(
        mensajes,
        elegido.grupo == null
            ? '${lider.nombre} quedó sin grupo.'
            : '${lider.nombre} y su gente quedaron en ${elegido.grupo!.nombre}.',
      );
    } on ErrorDeApi catch (error) {
      mensajes.showSnackBar(SnackBar(content: Text(error.mensaje)));
    }
  }

  void _avisar(ScaffoldMessengerState mensajes, String mensaje) {
    mensajes
      ..hideCurrentSnackBar()
      ..showSnackBar(SnackBar(content: Text(mensaje)));
    alCambiar();
  }

  /// Dos personas pueden llamarse igual, pero casi siempre es la misma escrita dos veces.
  String? _siYaExiste(String nombre) {
    final buscado = nombre.trim().toLowerCase();
    final igual = estructura.porId.values.where((l) => l.nombre.toLowerCase() == buscado).firstOrNull;
    if (igual == null) return null;
    final padre = estructura.encimaDe(igual).lastOrNull;
    return 'Ya hay alguien con ese nombre, ${padre == null ? 'como líder' : 'sublíder de ${padre.nombre}'}. '
        'Si es otra persona, agrégale algo que la distinga.';
  }
}
