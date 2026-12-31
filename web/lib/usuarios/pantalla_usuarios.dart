import 'package:go_router/go_router.dart';
import 'package:material_ui/material_ui.dart';

import '../comun/estados.dart';
import '../comun/formatos.dart';
import '../datos/api.dart';
import '../datos/modelos.dart';
import '../sesion/menu_de_usuario.dart';
import '../tema.dart';
import 'actividad.dart';
import 'dialogo_usuario.dart';

/// Quién puede entrar y a qué campañas. Solo la abre el administrador.
class PantallaUsuarios extends StatefulWidget {
  const PantallaUsuarios({required this.api, super.key});

  final Api api;

  @override
  State<PantallaUsuarios> createState() => _PantallaUsuariosState();
}

class _PantallaUsuariosState extends State<PantallaUsuarios> {
  late Future<(List<Usuario>, List<Campana>)> _datos = _pedir();

  Future<(List<Usuario>, List<Campana>)> _pedir() async => (await widget.api.usuarios(), await widget.api.campanas());

  void _recargar() => setState(() {
    _datos = _pedir();
  });

  Future<void> _crear(List<Campana> campanas) async {
    final creado = await crearUsuario(context, widget.api, campanas);
    if (creado == null || !mounted) return;
    _recargar();
    await mostrarClaveTemporal(context, creado);
  }

  Future<void> _editar(Usuario usuario, List<Campana> campanas) async {
    if (await editarUsuario(context, widget.api, campanas, usuario) != null && mounted) _recargar();
  }

  Future<void> _darClave(Usuario usuario) async {
    final si = await _preguntar(
      '¿Darle otra contraseña a ${usuario.nombre}?',
      'La que tiene deja de servir, y si está adentro sale de una vez. Al entrar con la temporal escoge una nueva.',
      'Dar otra',
    );
    if (!si) return;
    final entregada = await _intentar(() => widget.api.darClaveTemporal(usuario.id));
    if (entregada == null || !mounted) return;
    _recargar();
    await mostrarClaveTemporal(context, entregada);
  }

  Future<void> _activar(Usuario usuario) async {
    if (usuario.activo) {
      final si = await _preguntar(
        '¿Desactivar a ${usuario.nombre}?',
        'Sale de una vez y no puede volver a entrar. Se conserva lo que hizo, y lo puedes activar después.',
        'Desactivar',
      );
      if (!si) return;
    }
    if (await _intentar(() => widget.api.activarUsuario(usuario.id, si: !usuario.activo)) != null && mounted) {
      _recargar();
    }
  }

  Future<T?> _intentar<T>(Future<T> Function() pedido) async {
    final mensajes = ScaffoldMessenger.of(context);
    try {
      return await pedido();
    } on ErrorDeApi catch (error) {
      mensajes.showSnackBar(SnackBar(content: Text(error.mensaje)));
      return null;
    }
  }

  Future<bool> _preguntar(String titulo, String detalle, String accion) async =>
      await showDialog<bool>(
        context: context,
        builder: (dialogo) => AlertDialog(
          title: Text(titulo),
          content: SizedBox(width: 420, child: Text(detalle)),
          actions: [
            TextButton(onPressed: () => Navigator.pop(dialogo), child: const Text('Cancelar')),
            FilledButton(onPressed: () => Navigator.pop(dialogo, true), child: Text(accion)),
          ],
        ),
      ) ??
      false;

  @override
  Widget build(BuildContext context) => Scaffold(
    appBar: AppBar(
      backgroundColor: Colores.papel,
      leading: IconButton(
        tooltip: 'Volver a las campañas',
        onPressed: () => context.go('/'),
        icon: const Icon(Icons.arrow_back),
      ),
      title: const Text('Usuarios'),
      actions: const [MenuDeUsuario(), SizedBox(width: 8)],
    ),
    body: Esperar(
      dato: _datos,
      alReintentar: _recargar,
      construir: (context, datos) {
        final (usuarios, campanas) = datos;
        return ListView(
          padding: const EdgeInsets.symmetric(horizontal: 16, vertical: 24),
          children: [
            Center(
              child: ConstrainedBox(
                constraints: const BoxConstraints(maxWidth: 860),
                child: Column(
                  crossAxisAlignment: CrossAxisAlignment.start,
                  children: [
                    FilledButton.icon(
                      onPressed: () => _crear(campanas),
                      icon: const Icon(Icons.person_add_alt, size: 18),
                      label: const Text('Nuevo usuario'),
                    ),
                    const SizedBox(height: 16),
                    Material(
                      color: Colores.papel,
                      clipBehavior: Clip.antiAlias,
                      shape: RoundedRectangleBorder(
                        side: const BorderSide(color: Colores.linea),
                        borderRadius: BorderRadius.circular(8),
                      ),
                      child: Column(
                        children: [
                          for (final (i, usuario) in usuarios.indexed) ...[
                            if (i > 0) const Divider(),
                            _renglon(usuario, campanas),
                          ],
                        ],
                      ),
                    ),
                  ],
                ),
              ),
            ),
          ],
        );
      },
    ),
  );

  Widget _renglon(Usuario usuario, List<Campana> campanas) {
    final textos = Theme.of(context).textTheme;
    final suyas = [
      for (final c in campanas)
        if (usuario.campanas.contains(c.id)) c.nombre,
    ];
    final llegaA = usuario.rol == Rol.administrador
        ? 'Todas las campañas'
        : suyas.isEmpty
        ? 'Todavía sin campañas: no ve nada'
        : suyas.join(', ');
    final estado = !usuario.activo
        ? 'Desactivado'
        : usuario.ultimaEntradaEn == null
        ? 'No ha entrado'
        : 'Entró por última vez el ${diaYHora(usuario.ultimaEntradaEn!)}';
    return Padding(
      padding: const EdgeInsets.fromLTRB(16, 12, 8, 12),
      child: Row(
        children: [
          Expanded(
            child: Opacity(
              opacity: usuario.activo ? 1 : .6,
              child: Column(
                crossAxisAlignment: CrossAxisAlignment.start,
                children: [
                  Text.rich(
                    TextSpan(
                      children: [
                        TextSpan(text: usuario.nombre, style: textos.titleSmall),
                        TextSpan(text: '  ${usuario.usuario}', style: textos.bodySmall),
                      ],
                    ),
                  ),
                  Text('${usuario.rol.nombre}. $llegaA'),
                  Text(estado, style: textos.bodySmall),
                ],
              ),
            ),
          ),
          PopupMenuButton<void Function()>(
            tooltip: 'Opciones de ${usuario.nombre}',
            onSelected: (hacer) => hacer(),
            itemBuilder: (_) => [
              PopupMenuItem(
                value: () => mostrarActividad(context, widget.api, usuario),
                child: const Text('Ver qué ha hecho'),
              ),
              PopupMenuItem(value: () => _editar(usuario, campanas), child: const Text('Cambiar sus datos')),
              if (usuario.rol != Rol.administrador) ...[
                PopupMenuItem(value: () => _darClave(usuario), child: const Text('Dar otra contraseña')),
                PopupMenuItem(value: () => _activar(usuario), child: Text(usuario.activo ? 'Desactivar' : 'Activar')),
              ],
            ],
          ),
        ],
      ),
    );
  }
}
