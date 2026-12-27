import 'package:material_ui/material_ui.dart';
import 'package:pointer_interceptor/pointer_interceptor.dart';

/// Nada se quita sin explicación: hay que decir por qué. Devuelve `null` si la persona cancela.
Future<String?> pedirMotivo(
  BuildContext context, {
  required String titulo,
  required String consecuencia,
  required String ejemplo,
  required String accion,
}) => showDialog<String>(
  context: context,
  // En la revisión el cuadro puede quedar encima de la hoja, que se quedaría con los clics.
  builder: (_) => Center(
    child: PointerInterceptor(
      child: _PedirMotivo(titulo: titulo, consecuencia: consecuencia, ejemplo: ejemplo, accion: accion),
    ),
  ),
);

class _PedirMotivo extends StatefulWidget {
  const _PedirMotivo({required this.titulo, required this.consecuencia, required this.ejemplo, required this.accion});

  final String titulo;
  final String consecuencia;
  final String ejemplo;
  final String accion;

  @override
  State<_PedirMotivo> createState() => _PedirMotivoState();
}

class _PedirMotivoState extends State<_PedirMotivo> {
  final _motivo = TextEditingController();

  @override
  void dispose() {
    _motivo.dispose();
    super.dispose();
  }

  void _aceptar() {
    final motivo = _motivo.text.trim();
    if (motivo.isNotEmpty) Navigator.pop(context, motivo);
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
          Text(widget.consecuencia),
          TextField(
            controller: _motivo,
            autofocus: true,
            maxLength: 200,
            onSubmitted: (_) => _aceptar(),
            decoration: InputDecoration(labelText: 'Motivo', hintText: widget.ejemplo),
          ),
        ],
      ),
    ),
    actions: [
      TextButton(onPressed: () => Navigator.pop(context), child: const Text('Cancelar')),
      ListenableBuilder(
        listenable: _motivo,
        builder: (context, _) =>
            FilledButton(onPressed: _motivo.text.trim().isEmpty ? null : _aceptar, child: Text(widget.accion)),
      ),
    ],
  );
}
