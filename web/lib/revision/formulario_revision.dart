import 'package:material_ui/material_ui.dart';

import '../comun/formatos.dart';
import '../comun/pedir_motivo.dart';
import '../datos/api.dart';
import '../datos/modelos.dart';
import '../tema.dart';
import 'hoja.dart';

/// Un registro dudoso: arriba lo que se leyó, abajo lo que es correcto según la persona que revisa.
class FormularioRevision extends StatefulWidget {
  const FormularioRevision({
    required this.api,
    required this.campana,
    required this.apoyo,
    required this.hoja,
    required this.alResolver,
    super.key,
  });

  final Api api;
  final Campana campana;
  final Apoyo apoyo;

  /// Para abrirla aparte. `null` si no hay documento o si ya se ve al lado.
  final Hoja? hoja;
  final VoidCallback alResolver;

  @override
  State<FormularioRevision> createState() => _FormularioRevisionState();
}

class _FormularioRevisionState extends State<FormularioRevision> {
  late final _cedula = TextEditingController(
    text: widget.apoyo.cedulaMalEscrita ?? widget.apoyo.cedula ?? widget.apoyo.cedulaLeida,
  );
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

  void _marcarMalEscrita() => _enviar(() async {
    final marcado = await widget.api.marcarMalEscrita(widget.campana.id, widget.apoyo.id, cedula: _cedula.text);
    return marcado.advertencia ?? 'Guardada como mal escrita.';
  });

  Future<void> _descartar() async {
    final motivo = await pedirMotivo(
      context,
      titulo: '¿Descartar este registro?',
      consecuencia: 'No contará para el líder y no se puede deshacer. En el listado queda como descartado.',
      ejemplo: 'El renglón está tachado en la hoja',
      accion: 'Descartar',
    );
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
    final malEscrita = apoyo.situacion == Situacion.malEscrita;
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
                'Entregado por ${apoyo.entregadoPor} el ${lugar(apoyo.procedencia)}. Llegó por ${apoyo.origen.nombre.toLowerCase()}.',
                style: textos.bodySmall,
              ),
              if (widget.hoja case final hoja?)
                Padding(
                  padding: const EdgeInsets.only(top: 12),
                  child: Align(
                    alignment: Alignment.centerLeft,
                    child: OutlinedButton.icon(
                      onPressed: hoja.abrirAparte,
                      icon: Icon(hoja.seVeEnElNavegador ? Icons.open_in_new : Icons.download_outlined, size: 18),
                      label: Text(hoja.seVeEnElNavegador ? 'Ver la hoja' : 'Descargar el documento'),
                    ),
                  ),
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
              Text(
                malEscrita ? 'El número correcto, según el líder' : 'Lo correcto, según la hoja',
                style: textos.titleSmall,
              ),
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
                  if (!malEscrita)
                    OutlinedButton(
                      onPressed: puede ? _marcarMalEscrita : null,
                      child: const Text('Así está escrita en la hoja'),
                    ),
                  OutlinedButton(onPressed: puede ? _descartar : null, child: const Text('Descartar')),
                ],
              ),
              if (!malEscrita)
                Padding(
                  padding: const EdgeInsets.only(top: 12),
                  child: Text(
                    'Si el líder escribió mal el número, no lo adivines: escríbelo tal como está y toca '
                    '"Así está escrita en la hoja". No cuenta hasta que él dé el correcto.',
                    style: textos.bodySmall,
                  ),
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

  static String _motivo(Apoyo apoyo) {
    if (apoyo.cedulaMalEscrita != null) return 'La cédula está mal escrita en la hoja';
    if (apoyo.motivoRevision case final motivo?) return motivo[0].toUpperCase() + motivo.substring(1);
    return switch ((apoyo.cedula, apoyo.nombre)) {
      (null, null) => 'No se pudo leer ni la cédula ni el nombre',
      (null, _) => 'Lo que se leyó no tiene forma de cédula',
      (_, null) => 'No se pudo leer el nombre',
      _ => 'Compara cada dígito con la hoja',
    };
  }
}
