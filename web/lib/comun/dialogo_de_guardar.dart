import 'package:material_ui/material_ui.dart';

import '../datos/api.dart';

/// Un diálogo que guarda algo en el backend. Si no lo acepta, dice por qué sin perder lo escrito; si lo acepta, se
/// cierra con lo que devuelva [guardar].
class DialogoDeGuardar<T extends Object> extends StatefulWidget {
  const DialogoDeGuardar({
    required this.titulo,
    required this.accion,
    required this.guardar,
    required this.campos,
    this.detalle,
    super.key,
  });

  final String titulo;
  final String? detalle;
  final String accion;

  /// `null` mientras falte algo por escribir.
  final Future<T> Function()? guardar;

  /// Recibe cómo guardar, para que también funcione la tecla Enter.
  final List<Widget> Function(VoidCallback guardar) campos;

  @override
  State<DialogoDeGuardar<T>> createState() => _DialogoDeGuardarState<T>();
}

class _DialogoDeGuardarState<T extends Object> extends State<DialogoDeGuardar<T>> {
  bool _guardando = false;
  String? _error;

  Future<void> _guardar() async {
    final guardar = widget.guardar;
    if (_guardando || guardar == null) return;
    setState(() {
      _guardando = true;
      _error = null;
    });
    try {
      final guardado = await guardar();
      if (mounted) Navigator.pop(context, guardado);
    } on ErrorDeApi catch (error) {
      if (!mounted) return;
      setState(() {
        _guardando = false;
        _error = error.mensaje;
      });
    }
  }

  @override
  Widget build(BuildContext context) => AlertDialog(
    title: Text(widget.titulo),
    scrollable: true,
    content: SizedBox(
      width: 420,
      child: Column(
        mainAxisSize: MainAxisSize.min,
        crossAxisAlignment: CrossAxisAlignment.stretch,
        spacing: 16,
        children: [
          if (widget.detalle case final detalle?) Text(detalle),
          ...widget.campos(_guardar),
          if (_error case final error?) MensajeDeError(error),
        ],
      ),
    ),
    actions: [
      TextButton(onPressed: _guardando ? null : () => Navigator.pop(context), child: const Text('Cancelar')),
      FilledButton(onPressed: _guardando || widget.guardar == null ? null : _guardar, child: Text(widget.accion)),
    ],
  );
}

/// Un error a la vista, que también anuncia el lector de pantalla.
class MensajeDeError extends StatelessWidget {
  const MensajeDeError(this.mensaje, {super.key});

  final String mensaje;

  @override
  Widget build(BuildContext context) => Semantics(
    liveRegion: true,
    child: Text(mensaje, style: TextStyle(color: Theme.of(context).colorScheme.error)),
  );
}
