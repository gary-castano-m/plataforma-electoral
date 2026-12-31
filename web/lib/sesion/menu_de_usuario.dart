import 'package:go_router/go_router.dart';
import 'package:material_ui/material_ui.dart';

import '../datos/api.dart';
import '../datos/modelos.dart';
import '../presentacion/presentacion.dart';
import 'sesion.dart';

/// Quién entró, y lo que puede hacer con su cuenta.
class MenuDeUsuario extends StatelessWidget {
  const MenuDeUsuario({super.key});

  Future<void> _salir(BuildContext context) async {
    final mensajes = ScaffoldMessenger.of(context);
    final presentacion = Presentacion.de(context);
    try {
      await Sesion.de(context).salir();
      presentacion.terminar();
    } on ErrorDeApi catch (error) {
      mensajes.showSnackBar(SnackBar(content: Text('No se cerró la sesión. ${error.mensaje}')));
    }
  }

  @override
  Widget build(BuildContext context) {
    final sesion = Sesion.de(context);
    final usuario = sesion.usuario;
    if (usuario == null) return const SizedBox.shrink();
    return PopupMenuButton<void Function()>(
      tooltip: 'Tu cuenta',
      // Este botón no toma el color de la barra por su cuenta, como sí lo hacen los demás.
      iconColor: IconButtonTheme.of(context).style?.foregroundColor?.resolve({}),
      icon: const Icon(Icons.account_circle_outlined),
      onSelected: (hacer) => hacer(),
      itemBuilder: (_) => [
        PopupMenuItem(
          enabled: false,
          child: ListTile(
            contentPadding: EdgeInsets.zero,
            title: Text(usuario.nombre),
            subtitle: Text(usuario.rol.nombre),
          ),
        ),
        const PopupMenuDivider(),
        if (sesion.puede(Permiso.administrar))
          PopupMenuItem(value: () => context.go('/usuarios'), child: const Text('Usuarios')),
        PopupMenuItem(value: () => context.go('/clave'), child: const Text('Cambiar contraseña')),
        PopupMenuItem(value: () => _salir(context), child: const Text('Salir')),
      ],
    );
  }
}
