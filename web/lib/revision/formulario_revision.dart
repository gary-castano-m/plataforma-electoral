import 'package:material_ui/material_ui.dart';

import '../comun/formatos.dart';
import '../datos/api.dart';
import '../datos/modelos.dart';
import '../tema.dart';

/// Un registro dudoso: arriba lo que se leyó, abajo lo que es correcto según la persona que revisa.
class FormularioRevision extends StatefulWidget {
  const FormularioRevision({
    required this.api,
    required this.campana,
    required this.apoyo,
    required this.alResolver,
    super.key,
  });

  final Api api;
  final Campana campana;
  final Apoyo apoyo;
  final VoidCallback alResolver;

  @override
  State<FormularioRevision> createState() => _FormularioRevisionState();
}

class _FormularioRevisionState extends State<FormularioRevision> {
  late final _cedula = TextEditingController(text: widget.apoyo.cedula ?? widget.apoyo.cedulaLeida);
  late final _nombre = TextEditingController(text: widget.apoyo.nombre ?? widget.apoyo.nombreLeido);
  late final _celular = TextEditingController(text: widget.apoyo.celular);
  late final _puesto = TextEditingController(text: widget.apoyo.puestoReportado);
  final _focoCedula = FocusNode();
  bool _enviando = false;
  String? _error;

  @override
  void dispose() {
    for (final campo in [_cedula, _nombre, _celular, _puesto]) {
      campo.dispose();
    }
    _focoCedula.dispose();
    super.dispose();
  }

  Future<void> _enviar(Future<String> Function() decision) async {
    if (_enviando) return;
    final mensajes = ScaffoldMessenger.of(context);
    setState(() {
      _enviando = true;
      _error = null;
    });
    try {
      final resultado = await decision();
      mensajes
        ..hideCurrentSnackBar()
        ..showSnackBar(SnackBar(content: Text(resultado)));
      if (mounted) widget.alResolver();
    } on ErrorDeApi catch (error) {
      if (mounted) {
        setState(() => _error = error.mensaje);
        // El cursor vuelve a la cédula, para corregir sin soltar el teclado.
        _focoCedula.requestFocus();
      }
    } finally {
      if (mounted) setState(() => _enviando = false);
    }
  }

  // Las reglas de la cédula viven en el backend. Aquí no se repiten: si algo está mal, se muestra lo que él diga.
  void _confirmar() => _enviar(() async {
    final confirmado = await widget.api.confirmar(
      widget.campana.id,
      widget.apoyo.id,
      cedula: _cedula.text,
      nombre: _nombre.text,
      celular: _celular.text,
      puestoReportado: _puesto.text,
    );
    return 'Confirmado: ${confirmado.nombre}. ${confirmado.advertencia ?? ''}';
  });

  Future<void> _descartar() async {
    final motivo = await showDialog<String>(context: context, builder: (_) => const _PedirMotivo());
    if (motivo == null || !mounted) return;
    await _enviar(() async {
      await widget.api.descartar(widget.campana.id, widget.apoyo.id, motivo: motivo);
      return 'Registro descartado.';
    });
  }

  @override
  Widget build(BuildContext context) {
    final textos = Theme.of(context).textTheme;
    final apoyo = widget.apoyo;
    final recibeCambios = widget.campana.recibeCambios;
    final puede = recibeCambios && !_enviando;
    return SingleChildScrollView(
      padding: const EdgeInsets.all(24),
      child: Align(
        alignment: Alignment.topLeft,
        child: ConstrainedBox(
          constraints: const BoxConstraints(maxWidth: 560),
          child: Column(
            crossAxisAlignment: CrossAxisAlignment.stretch,
            children: [
              Text(_motivo(apoyo), style: textos.titleMedium),
              const SizedBox(height: 4),
              Text(
                'Entregado por ${apoyo.entregadoPor}. Llegó por ${apoyo.origen.nombre.toLowerCase()} el ${diaYHora(apoyo.creadoEn)}',
                style: textos.bodySmall,
              ),
              const SizedBox(height: 20),
              DecoratedBox(
                decoration: BoxDecoration(
                  color: Colores.papel,
                  border: Border.all(color: Colores.linea),
                  borderRadius: BorderRadius.circular(8),
                ),
                child: Padding(
                  padding: const EdgeInsets.all(16),
                  child: Column(
                    crossAxisAlignment: CrossAxisAlignment.start,
                    children: [
                      Text('Lo que se leyó', style: textos.bodySmall),
                      const SizedBox(height: 4),
                      SelectableText(
                        apoyo.cedulaLeida.trim().isEmpty ? 'Cédula sin leer' : apoyo.cedulaLeida,
                        style: textos.headlineSmall?.copyWith(letterSpacing: 1, fontFeatures: cifrasAlineadas),
                      ),
                      SelectableText(apoyo.nombreLeido.trim().isEmpty ? 'Nombre sin leer' : apoyo.nombreLeido),
                    ],
                  ),
                ),
              ),
              const SizedBox(height: 24),
              Text('Lo correcto, según la hoja', style: textos.titleSmall),
              const SizedBox(height: 12),
              ListenableBuilder(
                listenable: _cedula,
                builder: (context, _) => TextField(
                  controller: _cedula,
                  focusNode: _focoCedula,
                  enabled: recibeCambios,
                  autofocus: true,
                  keyboardType: TextInputType.number,
                  onSubmitted: (_) => _confirmar(),
                  style: const TextStyle(fontSize: 18, letterSpacing: 1, fontFeatures: cifrasAlineadas),
                  decoration: InputDecoration(
                    labelText: 'Cédula',
                    // Contar dígitos a ojo es donde más se falla.
                    helperText: contar(_digitos(_cedula.text), 'dígito', 'dígitos'),
                  ),
                ),
              ),
              const SizedBox(height: 16),
              _campo(_nombre, 'Nombre', recibeCambios),
              const SizedBox(height: 16),
              _campo(_celular, 'Celular (opcional)', recibeCambios),
              const SizedBox(height: 16),
              _campo(_puesto, 'Puesto de votación que escribió (opcional)', recibeCambios),
              if (_error case final error?)
                Padding(
                  padding: const EdgeInsets.only(top: 16),
                  child: Semantics(
                    liveRegion: true,
                    child: Text(error, style: TextStyle(color: Theme.of(context).colorScheme.error)),
                  ),
                ),
              const SizedBox(height: 24),
              Wrap(
                spacing: 12,
                runSpacing: 12,
                children: [
                  FilledButton(onPressed: puede ? _confirmar : null, child: const Text('Confirmar')),
                  OutlinedButton(onPressed: puede ? _descartar : null, child: const Text('Descartar')),
                ],
              ),
            ],
          ),
        ),
      ),
    );
  }

  Widget _campo(TextEditingController controlador, String nombre, bool activo) => TextField(
    controller: controlador,
    enabled: activo,
    onSubmitted: (_) => _confirmar(),
    decoration: InputDecoration(labelText: nombre),
  );

  static int _digitos(String texto) => RegExp(r'\d').allMatches(texto).length;

  static String _motivo(Apoyo apoyo) => switch ((apoyo.cedula, apoyo.nombre)) {
    (null, null) => 'No se pudo leer ni la cédula ni el nombre',
    (null, _) => 'Lo que se leyó no tiene forma de cédula',
    (_, null) => 'No se pudo leer el nombre',
    _ => 'Compara cada dígito con la hoja',
  };
}

/// Nada se quita sin explicación: para descartar hay que decir por qué.
class _PedirMotivo extends StatefulWidget {
  const _PedirMotivo();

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
    title: const Text('¿Descartar este registro?'),
    content: SizedBox(
      width: 420,
      child: Column(
        mainAxisSize: MainAxisSize.min,
        crossAxisAlignment: CrossAxisAlignment.start,
        spacing: 16,
        children: [
          const Text('No contará para el líder y no se puede deshacer. En el listado queda como descartado.'),
          TextField(
            controller: _motivo,
            autofocus: true,
            maxLength: 200,
            onSubmitted: (_) => _aceptar(),
            decoration: const InputDecoration(labelText: 'Motivo', hintText: 'El renglón está tachado en la hoja'),
          ),
        ],
      ),
    ),
    actions: [
      TextButton(onPressed: () => Navigator.pop(context), child: const Text('Cancelar')),
      ListenableBuilder(
        listenable: _motivo,
        builder: (context, _) =>
            FilledButton(onPressed: _motivo.text.trim().isEmpty ? null : _aceptar, child: const Text('Descartar')),
      ),
    ],
  );
}
