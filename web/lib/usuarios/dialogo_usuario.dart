import 'package:flutter/services.dart';
import 'package:material_ui/material_ui.dart';

import '../comun/dialogo_de_guardar.dart';
import '../datos/api.dart';
import '../datos/modelos.dart';

Future<ClaveEntregada?> crearUsuario(BuildContext context, Api api, List<Campana> campanas) =>
    showDialog<ClaveEntregada>(
      context: context,
      builder: (_) => _DialogoUsuario<ClaveEntregada>(campanas: campanas, guardar: api.crearUsuario),
    );

Future<Usuario?> editarUsuario(BuildContext context, Api api, List<Campana> campanas, Usuario usuario) =>
    showDialog<Usuario>(
      context: context,
      builder: (_) => _DialogoUsuario<Usuario>(
        campanas: campanas,
        antes: usuario,
        guardar: (datos) => api.cambiarUsuario(usuario.id, datos),
      ),
    );

class _DialogoUsuario<T extends Object> extends StatefulWidget {
  const _DialogoUsuario({required this.campanas, required this.guardar, this.antes});

  final List<Campana> campanas;
  final Future<T> Function(DatosDeUsuario datos) guardar;

  /// `null` si es nuevo.
  final Usuario? antes;

  @override
  State<_DialogoUsuario<T>> createState() => _DialogoUsuarioState<T>();
}

class _DialogoUsuarioState<T extends Object> extends State<_DialogoUsuario<T>> {
  late final _nombre = TextEditingController(text: widget.antes?.nombre);
  late final _usuario = TextEditingController(text: widget.antes?.usuario);
  late Rol? _rol = widget.antes?.rol;
  late Set<String> _campanas = {...?widget.antes?.campanas};

  @override
  void dispose() {
    _nombre.dispose();
    _usuario.dispose();
    super.dispose();
  }

  /// `null` mientras falte algo.
  DatosDeUsuario? get _datos {
    final rol = _rol;
    if (rol == null || _nombre.text.trim().isEmpty || _usuario.text.trim().isEmpty) return null;
    if (rol.deUnaSolaCampana && _campanas.length != 1) return null;
    return (nombre: _nombre.text, usuario: _usuario.text, rol: rol, campanas: _campanas);
  }

  void _elegirRol(Rol? rol) => setState(() {
    _rol = rol;
    // Si llegaba a varias, que se diga cuál: dejarle una cualquiera sería mostrarle la de otro.
    if (rol != null && rol.deUnaSolaCampana && _campanas.length > 1) _campanas = {};
  });

  @override
  Widget build(BuildContext context) => ListenableBuilder(
    listenable: Listenable.merge([_nombre, _usuario]),
    builder: (context, _) {
      final datos = _datos;
      final esAdministrador = widget.antes?.rol == Rol.administrador;
      return DialogoDeGuardar<T>(
        titulo: widget.antes == null ? 'Nuevo usuario' : 'Datos de ${widget.antes!.nombre}',
        accion: widget.antes == null ? 'Crear' : 'Guardar',
        guardar: datos == null ? null : () => widget.guardar(datos),
        campos: (guardar) => [
          TextField(
            controller: _nombre,
            textCapitalization: TextCapitalization.words,
            decoration: const InputDecoration(labelText: 'Nombre'),
          ),
          TextField(
            controller: _usuario,
            autocorrect: false,
            onSubmitted: (_) => guardar(),
            decoration: const InputDecoration(
              labelText: 'Usuario, con el que va a entrar',
              hintText: 'marta.perez',
              helperText: 'Sin tildes ni espacios',
            ),
          ),
          if (!esAdministrador)
            DropdownMenu<Rol>(
              expandedInsets: EdgeInsets.zero,
              label: const Text('Tipo de usuario'),
              initialSelection: _rol,
              requestFocusOnTap: false,
              helperText: _rol?.explicacion,
              dropdownMenuEntries: [
                for (final rol in Rol.values)
                  if (rol != Rol.administrador) DropdownMenuEntry(value: rol, label: rol.nombre),
              ],
              onSelected: _elegirRol,
            ),
          if (_rol case final rol? when !esAdministrador)
            rol.deUnaSolaCampana
                ? DropdownMenu<String>(
                    key: ValueKey(rol),
                    expandedInsets: EdgeInsets.zero,
                    menuHeight: 320,
                    label: const Text('Su campaña'),
                    initialSelection: _campanas.firstOrNull,
                    requestFocusOnTap: false,
                    dropdownMenuEntries: [
                      for (final c in widget.campanas) DropdownMenuEntry(value: c.id, label: c.nombre),
                    ],
                    onSelected: (elegida) => setState(() => _campanas = {?elegida}),
                  )
                : Column(
                    crossAxisAlignment: CrossAxisAlignment.stretch,
                    children: [
                      Text('Campañas en las que ayuda', style: Theme.of(context).textTheme.titleSmall),
                      for (final c in widget.campanas)
                        CheckboxListTile(
                          contentPadding: EdgeInsets.zero,
                          controlAffinity: ListTileControlAffinity.leading,
                          dense: true,
                          title: Text(c.nombre),
                          value: _campanas.contains(c.id),
                          onChanged: (si) => setState(() => si! ? _campanas.add(c.id) : _campanas.remove(c.id)),
                        ),
                    ],
                  ),
        ],
      );
    },
  );
}

/// La única vez que se ve la contraseña temporal: después solo queda cifrada.
Future<void> mostrarClaveTemporal(BuildContext context, ClaveEntregada entregada) => showDialog<void>(
  context: context,
  // Un toque afuera la perdería.
  barrierDismissible: false,
  builder: (dialogo) => AlertDialog(
    title: Text('Dale estos datos a ${entregada.usuario.nombre}'),
    content: SizedBox(
      width: 420,
      child: Column(
        mainAxisSize: MainAxisSize.min,
        crossAxisAlignment: CrossAxisAlignment.start,
        spacing: 12,
        children: [
          SelectableText.rich(
            TextSpan(
              style: Theme.of(dialogo).textTheme.titleMedium,
              text: 'Usuario: ${entregada.usuario.usuario}\nContraseña temporal: ${entregada.clave}',
            ),
          ),
          const Text(
            'Esta contraseña no se puede volver a ver. Dásela solo a esa persona: al entrar por primera vez escoge la '
            'suya, y esta deja de servir.',
          ),
        ],
      ),
    ),
    actions: [
      TextButton(
        onPressed: () => Clipboard.setData(
          ClipboardData(text: 'Usuario: ${entregada.usuario.usuario}\nContraseña temporal: ${entregada.clave}'),
        ),
        child: const Text('Copiar'),
      ),
      FilledButton(onPressed: () => Navigator.pop(dialogo), child: const Text('Listo')),
    ],
  ),
);
