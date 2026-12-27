import 'package:material_ui/material_ui.dart';

import 'dialogo_de_guardar.dart';

/// Pide un nombre, u otro dato de un solo renglón, y lo guarda. Devuelve lo que devuelva [guardar], o `null` si la persona cancela.
Future<T?> pedirNombre<T extends Object>(
  BuildContext context, {
  required String titulo,
  required String accion,
  required Future<T> Function(String nombre) guardar,
  String etiqueta = 'Nombre',
  String inicial = '',
  bool opcional = false,
  String? detalle,
  String? Function(String nombre)? advertencia,
}) => showDialog<T>(
  context: context,
  builder: (_) => _PedirNombre<T>(
    titulo: titulo,
    accion: accion,
    guardar: guardar,
    etiqueta: etiqueta,
    inicial: inicial,
    opcional: opcional,
    detalle: detalle,
    advertencia: advertencia,
  ),
);

class _PedirNombre<T extends Object> extends StatefulWidget {
  const _PedirNombre({
    required this.titulo,
    required this.accion,
    required this.guardar,
    required this.etiqueta,
    required this.inicial,
    required this.opcional,
    required this.detalle,
    required this.advertencia,
  });

  final String titulo;
  final String accion;
  final Future<T> Function(String nombre) guardar;
  final String etiqueta;
  final String inicial;

  /// Si se puede guardar vacío.
  final bool opcional;
  final String? detalle;

  /// Algo que conviene saber antes de guardar, como que ya hay alguien con ese nombre. No lo impide.
  final String? Function(String nombre)? advertencia;

  @override
  State<_PedirNombre<T>> createState() => _PedirNombreState<T>();
}

class _PedirNombreState<T extends Object> extends State<_PedirNombre<T>> {
  late final _nombre = TextEditingController(text: widget.inicial);

  @override
  void dispose() {
    _nombre.dispose();
    super.dispose();
  }

  @override
  Widget build(BuildContext context) => ListenableBuilder(
    listenable: _nombre,
    builder: (context, _) => DialogoDeGuardar<T>(
      titulo: widget.titulo,
      detalle: widget.detalle,
      accion: widget.accion,
      guardar: !widget.opcional && _nombre.text.trim().isEmpty ? null : () => widget.guardar(_nombre.text),
      campos: (guardar) => [
        TextField(
          controller: _nombre,
          autofocus: true,
          // Si no se acepta, el foco vuelve aquí: seleccionarlo todo haría que la siguiente tecla borrara lo escrito.
          selectAllOnFocus: false,
          textCapitalization: TextCapitalization.words,
          // Con onSubmitted el campo perdería el foco, y si el nombre no sirve hay que poder seguir escribiendo.
          onEditingComplete: guardar,
          decoration: InputDecoration(
            labelText: widget.etiqueta,
            helperText: widget.advertencia?.call(_nombre.text),
            helperMaxLines: 3,
          ),
        ),
      ],
    ),
  );
}
