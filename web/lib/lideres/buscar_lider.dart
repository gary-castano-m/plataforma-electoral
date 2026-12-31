import 'package:material_ui/material_ui.dart';

import '../comun/dialogo_de_guardar.dart';
import '../datos/api.dart';
import '../datos/modelos.dart';
import '../tema.dart';
import 'dialogo_lider.dart';

/// El primer paso al recibir un listado: mirar si quien lo trae ya está inscrito. Quien recibe puede no conocerlo,
/// y sin buscar lo inscribiría otra vez.
class BuscarLider extends StatefulWidget {
  const BuscarLider({
    required this.api,
    required this.campanaId,
    required this.estructura,
    required this.alElegir,
    required this.alInscribir,
    super.key,
  });

  final Api api;
  final String campanaId;
  final Estructura estructura;

  /// Recibe el id del que ya estaba.
  final ValueChanged<String> alElegir;

  /// Recibe el id del nuevo, que todavía no está en [estructura].
  final ValueChanged<String> alInscribir;

  @override
  State<BuscarLider> createState() => _BuscarLiderState();
}

class _BuscarLiderState extends State<BuscarLider> {
  final _cedula = TextEditingController();
  final _celular = TextEditingController();
  final _nombre = TextEditingController();
  bool _buscando = false;
  String? _error;

  /// `null` si no se ha buscado, o si se cambió algo después de buscar.
  List<LiderEncontrado>? _encontrados;

  List<TextEditingController> get _campos => [_cedula, _celular, _nombre];

  @override
  void dispose() {
    for (final campo in _campos) {
      campo.dispose();
    }
    super.dispose();
  }

  Future<void> _buscar() async {
    if (_buscando || _campos.every((campo) => campo.text.trim().isEmpty)) return;
    setState(() {
      _buscando = true;
      _error = null;
      _encontrados = null;
    });
    List<LiderEncontrado>? encontrados;
    String? error;
    try {
      encontrados = await widget.api.buscarLider(
        widget.campanaId,
        cedula: _cedula.text,
        celular: _celular.text,
        nombre: _nombre.text,
      );
    } on ErrorDeApi catch (e) {
      error = e.mensaje;
    }
    if (!mounted) return;
    setState(() {
      _buscando = false;
      _error = error;
      _encontrados = encontrados;
    });
  }

  Future<void> _inscribir() async {
    final inscrito = await inscribirLider(
      context,
      widget.api,
      widget.campanaId,
      widget.estructura,
      cedula: _cedula.text,
      celular: _celular.text,
      nombre: _nombre.text,
    );
    if (inscrito != null && mounted) widget.alInscribir(inscrito.id);
  }

  @override
  Widget build(BuildContext context) {
    final textos = Theme.of(context).textTheme;
    final encontrados = _encontrados;
    return Column(
      crossAxisAlignment: CrossAxisAlignment.start,
      children: [
        Text('¿Quién lo entrega?', style: textos.titleMedium),
        Text(
          'Escribe lo que sepas, para ver si ya está inscrito. La cédula es lo más seguro.',
          style: textos.bodySmall,
        ),
        const SizedBox(height: 12),
        Wrap(
          spacing: 12,
          runSpacing: 12,
          crossAxisAlignment: WrapCrossAlignment.center,
          children: [
            for (final (campo, nombre, ancho, teclado) in [
              (_cedula, 'Cédula', 180.0, TextInputType.number),
              (_celular, 'Celular', 180.0, TextInputType.phone),
              (_nombre, 'Nombre o apodo', 260.0, TextInputType.name),
            ])
              SizedBox(
                width: ancho,
                child: TextField(
                  controller: campo,
                  keyboardType: teclado,
                  // Lo encontrado era para otros datos: dejarlo a la vista haría elegir a quien no es.
                  onChanged: (_) => setState(() => _encontrados = null),
                  onSubmitted: (_) => _buscar(),
                  decoration: InputDecoration(labelText: nombre),
                ),
              ),
            FilledButton.icon(
              onPressed: _buscando || _campos.every((campo) => campo.text.trim().isEmpty) ? null : _buscar,
              icon: const Icon(Icons.search, size: 18),
              label: const Text('Buscar'),
            ),
          ],
        ),
        if (_error case final error?) Padding(padding: const EdgeInsets.only(top: 12), child: MensajeDeError(error)),
        if (encontrados != null) ...[
          const SizedBox(height: 16),
          Text(
            encontrados.isEmpty ? 'Nadie de esta campaña coincide.' : '¿Es alguno de estos?',
            style: textos.titleSmall,
          ),
          for (final encontrado in encontrados) _renglon(context, encontrado),
          const SizedBox(height: 12),
          OutlinedButton.icon(
            onPressed: _inscribir,
            icon: const Icon(Icons.person_add_alt, size: 18),
            label: Text(encontrados.isEmpty ? 'Inscribirlo' : 'No es ninguno, inscribirlo'),
          ),
        ],
      ],
    );
  }

  Widget _renglon(BuildContext context, LiderEncontrado encontrado) {
    final textos = Theme.of(context).textTheme;
    final quien = [
      encontrado.codigo,
      if (encontrado.apodo case final apodo?) '"$apodo"',
      if (encontrado.trabajaPara case final jefe?) 'trabaja para $jefe',
    ].join(', ');
    return Padding(
      padding: const EdgeInsets.only(top: 8),
      child: DecoratedBox(
        decoration: BoxDecoration(
          color: Colores.papel,
          border: Border.all(color: Colores.linea),
          borderRadius: BorderRadius.circular(8),
        ),
        child: Padding(
          padding: const EdgeInsets.all(12),
          child: Row(
            spacing: 12,
            children: [
              Expanded(
                child: Column(
                  crossAxisAlignment: CrossAxisAlignment.start,
                  children: [
                    Text(encontrado.nombre, style: textos.titleSmall),
                    Text(quien, style: textos.bodySmall),
                    Text(encontrado.explicacion),
                  ],
                ),
              ),
              FilledButton(onPressed: () => widget.alElegir(encontrado.id), child: const Text('Es este')),
            ],
          ),
        ),
      ),
    );
  }
}
