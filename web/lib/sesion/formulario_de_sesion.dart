import 'package:material_ui/material_ui.dart';

import '../comun/dialogo_de_guardar.dart';
import '../datos/api.dart';
import '../tema.dart';

/// La hoja centrada de entrar y de cambiar la contraseña.
class FormularioDeSesion extends StatefulWidget {
  const FormularioDeSesion({
    required this.titulo,
    required this.accion,
    required this.completo,
    required this.guardar,
    required this.controladores,
    required this.campos,
    this.detalle,
    this.pie,
    this.otraAccion,
    super.key,
  });

  final String titulo;
  final String? detalle;
  final String accion;

  /// Si ya está todo lo que hace falta.
  final bool Function() completo;
  final Future<void> Function() guardar;
  final List<TextEditingController> controladores;
  final List<Widget> Function(VoidCallback guardar) campos;
  final String? pie;
  final Widget? otraAccion;

  @override
  State<FormularioDeSesion> createState() => _FormularioDeSesionState();
}

class _FormularioDeSesionState extends State<FormularioDeSesion> {
  late final _escrito = Listenable.merge(widget.controladores);
  bool _guardando = false;
  String? _error;

  Future<void> _guardar() async {
    if (_guardando || !widget.completo()) return;
    setState(() {
      _guardando = true;
      _error = null;
    });
    String? error;
    try {
      await widget.guardar();
    } on ErrorDeApi catch (e) {
      error = e.mensaje;
    }
    if (!mounted) return;
    setState(() {
      _guardando = false;
      _error = error;
    });
  }

  @override
  Widget build(BuildContext context) {
    final textos = Theme.of(context).textTheme;
    return Scaffold(
      body: SafeArea(
        child: Center(
          child: SingleChildScrollView(
            padding: const EdgeInsets.all(16),
            child: ConstrainedBox(
              constraints: const BoxConstraints(maxWidth: 420),
              child: Material(
                color: Colores.papel,
                shape: RoundedRectangleBorder(
                  side: const BorderSide(color: Colores.linea),
                  borderRadius: BorderRadius.circular(8),
                ),
                child: Padding(
                  padding: const EdgeInsets.all(24),
                  child: AutofillGroup(
                    child: ListenableBuilder(
                      listenable: _escrito,
                      builder: (context, _) => Column(
                        mainAxisSize: MainAxisSize.min,
                        crossAxisAlignment: CrossAxisAlignment.stretch,
                        spacing: 16,
                        children: [
                          Semantics(header: true, child: Text(widget.titulo, style: textos.headlineSmall)),
                          if (widget.detalle case final detalle?) Text(detalle),
                          ...widget.campos(_guardar),
                          if (_error case final error?) MensajeDeError(error),
                          FilledButton(
                            onPressed: _guardando || !widget.completo() ? null : _guardar,
                            child: Text(widget.accion),
                          ),
                          ?widget.otraAccion,
                          if (widget.pie case final pie?) Text(pie, style: textos.bodySmall),
                        ],
                      ),
                    ),
                  ),
                ),
              ),
            ),
          ),
        ),
      ),
    );
  }
}

/// Una contraseña, tapada mientras no se pida verla.
class CampoDeClave extends StatefulWidget {
  const CampoDeClave({
    required this.controlador,
    required this.nombre,
    this.esNueva = false,
    this.autofocus = false,
    this.error,
    this.alEnviar,
    super.key,
  });

  final TextEditingController controlador;
  final String nombre;

  /// Para que el navegador ofrezca guardarla en lugar de llenar la que ya conoce.
  final bool esNueva;
  final bool autofocus;
  final String? error;
  final VoidCallback? alEnviar;

  @override
  State<CampoDeClave> createState() => _CampoDeClaveState();
}

class _CampoDeClaveState extends State<CampoDeClave> {
  bool _tapada = true;

  @override
  Widget build(BuildContext context) => TextField(
    controller: widget.controlador,
    obscureText: _tapada,
    autofocus: widget.autofocus,
    autocorrect: false,
    enableSuggestions: false,
    autofillHints: [widget.esNueva ? AutofillHints.newPassword : AutofillHints.password],
    textInputAction: widget.alEnviar == null ? TextInputAction.next : TextInputAction.done,
    onSubmitted: widget.alEnviar == null ? null : (_) => widget.alEnviar!(),
    decoration: InputDecoration(
      labelText: widget.nombre,
      errorText: widget.error,
      suffixIcon: IconButton(
        tooltip: _tapada ? 'Ver lo que escribo' : 'Tapar',
        onPressed: () => setState(() => _tapada = !_tapada),
        icon: Icon(_tapada ? Icons.visibility_outlined : Icons.visibility_off_outlined),
      ),
    ),
  );
}
