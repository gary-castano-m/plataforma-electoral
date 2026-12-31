import 'package:go_router/go_router.dart';
import 'package:material_ui/material_ui.dart';

import 'formulario_de_sesion.dart';
import 'sesion.dart';

/// Escoger la contraseña propia. La primera vez es obligatorio: la temporal también la conoce quien la dio.
class PantallaClave extends StatefulWidget {
  const PantallaClave({super.key});

  @override
  State<PantallaClave> createState() => _PantallaClaveState();
}

class _PantallaClaveState extends State<PantallaClave> {
  final _actual = TextEditingController();
  final _nueva = TextEditingController();
  final _otraVez = TextEditingController();

  @override
  void dispose() {
    _actual.dispose();
    _nueva.dispose();
    _otraVez.dispose();
    super.dispose();
  }

  Future<void> _guardar() async {
    final mensajes = ScaffoldMessenger.of(context);
    final rutas = GoRouter.of(context);
    await Sesion.de(context).cambiarClave(actual: _actual.text, nueva: _nueva.text);
    mensajes.showSnackBar(const SnackBar(content: Text('Se guardó tu contraseña.')));
    rutas.go('/');
  }

  @override
  Widget build(BuildContext context) {
    final sesion = Sesion.de(context);
    final obligatorio = sesion.usuario?.debeCambiarClave ?? false;
    return FormularioDeSesion(
      titulo: obligatorio ? 'Escoge tu contraseña' : 'Cambiar contraseña',
      detalle:
          'Al menos 12 caracteres. Lo mejor es una frase de tres o cuatro palabras que no tengan que ver contigo: es '
          'fácil de recordar y difícil de adivinar.',
      accion: 'Guardar',
      completo: () => _actual.text.isNotEmpty && _nueva.text.isNotEmpty && _otraVez.text == _nueva.text,
      guardar: _guardar,
      controladores: [_actual, _nueva, _otraVez],
      campos: (guardar) => [
        CampoDeClave(
          controlador: _actual,
          nombre: obligatorio ? 'La temporal que te dieron' : 'La actual',
          autofocus: true,
        ),
        CampoDeClave(controlador: _nueva, nombre: 'La nueva', esNueva: true),
        CampoDeClave(
          controlador: _otraVez,
          nombre: 'La nueva, otra vez',
          esNueva: true,
          error: _otraVez.text.isEmpty || _nueva.text.startsWith(_otraVez.text) ? null : 'No es igual a la nueva',
          alEnviar: guardar,
        ),
      ],
      otraAccion: obligatorio
          ? TextButton(onPressed: sesion.salir, child: const Text('Salir'))
          : TextButton(onPressed: () => context.go('/'), child: const Text('Cancelar')),
    );
  }
}
