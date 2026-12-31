import 'package:material_ui/material_ui.dart';

import 'formulario_de_sesion.dart';
import 'sesion.dart';

class PantallaEntrar extends StatefulWidget {
  const PantallaEntrar({super.key});

  @override
  State<PantallaEntrar> createState() => _PantallaEntrarState();
}

class _PantallaEntrarState extends State<PantallaEntrar> {
  final _usuario = TextEditingController();
  final _clave = TextEditingController();

  @override
  void dispose() {
    _usuario.dispose();
    _clave.dispose();
    super.dispose();
  }

  @override
  Widget build(BuildContext context) => FormularioDeSesion(
    titulo: 'Plataforma Electoral',
    accion: 'Entrar',
    completo: () => _usuario.text.trim().isNotEmpty && _clave.text.isNotEmpty,
    // Al entrar, las rutas llevan a donde iba.
    guardar: () => Sesion.de(context).entrar(_usuario.text, _clave.text),
    controladores: [_usuario, _clave],
    campos: (guardar) => [
      TextField(
        controller: _usuario,
        autofocus: true,
        autocorrect: false,
        autofillHints: const [AutofillHints.username],
        textInputAction: TextInputAction.next,
        decoration: const InputDecoration(labelText: 'Usuario'),
      ),
      CampoDeClave(controlador: _clave, nombre: 'Contraseña', alEnviar: guardar),
    ],
    pie: 'Si olvidaste tu contraseña, pídele una temporal a quien administra la plataforma.',
  );
}
