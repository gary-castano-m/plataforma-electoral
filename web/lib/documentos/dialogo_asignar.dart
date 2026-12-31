import 'package:material_ui/material_ui.dart';

import '../comun/dialogo_de_guardar.dart';
import '../datos/api.dart';
import '../datos/modelos.dart';

/// Un mismo listado puede servirles a dos candidatos que no compiten. Se sube y se lee una vez, y cada campaña recibe su
/// copia. Devuelve el nombre de la campaña, o `null` si no se asignó.
Future<String?> asignarAOtraCampana(
  BuildContext context,
  Api api,
  String campanaId,
  Documento documento,
  List<CampanaParaAsignar> opciones,
) => showDialog<String>(
  context: context,
  builder: (_) => _DialogoAsignar(api: api, campanaId: campanaId, documento: documento, opciones: opciones),
);

class _DialogoAsignar extends StatefulWidget {
  const _DialogoAsignar({required this.api, required this.campanaId, required this.documento, required this.opciones});

  final Api api;
  final String campanaId;
  final Documento documento;
  final List<CampanaParaAsignar> opciones;

  @override
  State<_DialogoAsignar> createState() => _DialogoAsignarState();
}

class _DialogoAsignarState extends State<_DialogoAsignar> {
  /// Si solo sirve una, ya viene elegida.
  late CampanaParaAsignar? _destino = widget.opciones.where((c) => c.sePuede).singleOrNull;
  bool _autorizado = false;

  /// La campaña por la que el backend preguntó si los líderes son otras personas. Asignar otra vez es responder que sí.
  CampanaParaAsignar? _pregunto;

  Future<String> _asignar() async {
    final destino = _destino!;
    try {
      await widget.api.asignarDocumento(
        widget.campanaId,
        widget.documento.id,
        destino.campanaId,
        autorizado: _autorizado,
        esOtraPersona: _pregunto == destino,
      );
    } on ErrorDeApi catch (error) {
      if (error.esConflicto && mounted) setState(() => _pregunto = destino);
      rethrow;
    }
    return destino.nombre;
  }

  @override
  Widget build(BuildContext context) {
    final textos = Theme.of(context).textTheme;
    if (widget.opciones.isEmpty) {
      return AlertDialog(
        title: const Text('No hay otra campaña activa'),
        content: const Text('Para asignar este listado a otro candidato, primero tiene que existir su campaña.'),
        actions: [FilledButton(onPressed: () => Navigator.pop(context), child: const Text('Entendido'))],
      );
    }
    return DialogoDeGuardar<String>(
      titulo: 'Asignar ${widget.documento.nombre} a otra campaña',
      detalle:
          'Sirve cuando un líder trae en la misma hoja gente para dos candidatos que no compiten. No hay que subirla ni '
          'leerla otra vez: cada campaña recibe su copia y cuenta solo a los que votan en su territorio.',
      accion: _pregunto != null && _pregunto == _destino ? 'Son otras personas, asignarlo' : 'Asignar',
      guardar: _destino == null || !_autorizado ? null : _asignar,
      campos: (_) => [
        RadioGroup<CampanaParaAsignar>(
          groupValue: _destino,
          onChanged: (elegida) => setState(() => _destino = elegida),
          child: Column(
            children: [
              for (final opcion in widget.opciones)
                RadioListTile(
                  value: opcion,
                  enabled: opcion.sePuede,
                  contentPadding: EdgeInsets.zero,
                  title: Text(opcion.nombre),
                  subtitle: opcion.explicacion == null ? null : Text(opcion.explicacion!),
                ),
            ],
          ),
        ),
        if (widget.opciones.any((c) => c.sePuede)) ...[
          CheckboxListTile(
            contentPadding: EdgeInsets.zero,
            controlAffinity: ListTileControlAffinity.leading,
            title: const Text('Estas personas también autorizaron a ese candidato'),
            subtitle: const Text('Sin esa autorización no se pueden usar sus datos en la otra campaña.'),
            value: _autorizado,
            onChanged: (si) => setState(() => _autorizado = si!),
          ),
          Text(
            'Mira antes que ni la hoja ni el nombre del archivo mencionen a este candidato: en la otra campaña la van a '
            'poder abrir. Después, lo que revises o corrijas en una pasa a la otra; retirar o descartar se hace en cada una.',
            style: textos.bodySmall,
          ),
        ],
      ],
    );
  }
}
