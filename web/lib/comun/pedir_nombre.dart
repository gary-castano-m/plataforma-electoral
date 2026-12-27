import 'package:material_ui/material_ui.dart';

import '../datos/api.dart';

/// Pide un nombre y lo guarda. Si el backend no lo acepta, dice por qué sin perder lo escrito. Devuelve lo que
/// devuelva [guardar], o `null` si la persona cancela.
Future<T?> pedirNombre<T extends Object>(
  BuildContext context, {
  required String titulo,
  required String accion,
  required Future<T> Function(String nombre) guardar,
  String? detalle,
  String? Function(String nombre)? advertencia,
}) => showDialog<T>(
  context: context,
  builder: (_) =>
      _PedirNombre<T>(titulo: titulo, accion: accion, guardar: guardar, detalle: detalle, advertencia: advertencia),
);

class _PedirNombre<T extends Object> extends StatefulWidget {
  const _PedirNombre({
    required this.titulo,
    required this.accion,
    required this.guardar,
    required this.detalle,
    required this.advertencia,
  });

  final String titulo;
  final String accion;
  final Future<T> Function(String nombre) guardar;
  final String? detalle;

  /// Algo que conviene saber antes de guardar, como que ya hay alguien con ese nombre. No lo impide.
  final String? Function(String nombre)? advertencia;

  @override
  State<_PedirNombre<T>> createState() => _PedirNombreState<T>();
}

class _PedirNombreState<T extends Object> extends State<_PedirNombre<T>> {
  final _nombre = TextEditingController();
  bool _guardando = false;
  String? _error;

  @override
  void dispose() {
    _nombre.dispose();
    super.dispose();
  }

  Future<void> _guardar() async {
    if (_guardando || _nombre.text.trim().isEmpty) return;
    setState(() {
      _guardando = true;
      _error = null;
    });
    try {
      final guardado = await widget.guardar(_nombre.text);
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
    content: SizedBox(
      width: 420,
      child: Column(
        mainAxisSize: MainAxisSize.min,
        crossAxisAlignment: CrossAxisAlignment.start,
        spacing: 16,
        children: [
          if (widget.detalle case final detalle?) Text(detalle),
          ListenableBuilder(
            listenable: _nombre,
            builder: (context, _) => TextField(
              controller: _nombre,
              autofocus: true,
              textCapitalization: TextCapitalization.words,
              // Con onSubmitted el campo perdería el foco, y si el nombre no sirve hay que poder seguir escribiendo.
              onEditingComplete: _guardar,
              decoration: InputDecoration(
                labelText: 'Nombre',
                helperText: widget.advertencia?.call(_nombre.text),
                helperMaxLines: 3,
                errorText: _error,
                errorMaxLines: 3,
              ),
            ),
          ),
        ],
      ),
    ),
    actions: [
      TextButton(onPressed: _guardando ? null : () => Navigator.pop(context), child: const Text('Cancelar')),
      ListenableBuilder(
        listenable: _nombre,
        builder: (context, _) => FilledButton(
          onPressed: _guardando || _nombre.text.trim().isEmpty ? null : _guardar,
          child: Text(widget.accion),
        ),
      ),
    ],
  );
}
