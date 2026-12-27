import 'package:material_ui/material_ui.dart';

import '../comun/dialogo_de_guardar.dart';
import '../datos/api.dart';
import '../datos/modelos.dart';

/// Pregunta a qué cargo aspira la campaña y dónde. Devuelve la campaña guardada, o `null` si la persona cancela.
Future<Campana?> pedirTerritorio(BuildContext context, Api api, Campana campana) => showDialog<Campana>(
  context: context,
  builder: (_) => _DialogoTerritorio(api: api, campana: campana),
);

class _DialogoTerritorio extends StatefulWidget {
  const _DialogoTerritorio({required this.api, required this.campana});

  final Api api;
  final Campana campana;

  @override
  State<_DialogoTerritorio> createState() => _DialogoTerritorioState();
}

class _DialogoTerritorioState extends State<_DialogoTerritorio> {
  late Cargo? _cargo = widget.campana.territorio?.cargo ?? Cargo.delNombre(widget.campana.nombre);
  late final _departamento = TextEditingController(text: widget.campana.territorio?.departamento);
  late final _municipio = TextEditingController(text: widget.campana.territorio?.municipio);
  late final _localidad = TextEditingController(text: widget.campana.territorio?.localidad);

  @override
  void dispose() {
    for (final campo in [_departamento, _municipio, _localidad]) {
      campo.dispose();
    }
    super.dispose();
  }

  @override
  Widget build(BuildContext context) => ListenableBuilder(
    listenable: Listenable.merge([_departamento, _municipio, _localidad]),
    builder: (context, _) {
      final cargo = _cargo;
      final visibles = [
        (_departamento, 'Departamento'),
        if (cargo != null && cargo.pideMunicipio) (_municipio, 'Municipio'),
        if (cargo == Cargo.edil) (_localidad, 'Localidad'),
      ];
      final completo = cargo != null && visibles.every((campo) => campo.$1.text.trim().isNotEmpty);
      return DialogoDeGuardar<Campana>(
        titulo: 'Cargo y territorio',
        detalle: 'Solo cuenta quien vota donde el candidato aspira. ${_ejemplo(cargo)}',
        accion: 'Guardar',
        guardar: !completo
            ? null
            : () => widget.api.definirTerritorio(
                widget.campana.id,
                Territorio(
                  cargo: cargo,
                  departamento: _departamento.text,
                  municipio: cargo.pideMunicipio ? _municipio.text : null,
                  localidad: cargo == Cargo.edil ? _localidad.text : null,
                ),
              ),
        campos: (guardar) => [
          DropdownMenu<Cargo>(
            expandedInsets: EdgeInsets.zero,
            label: const Text('Cargo'),
            initialSelection: cargo,
            requestFocusOnTap: false,
            dropdownMenuEntries: [for (final c in Cargo.values) DropdownMenuEntry(value: c, label: c.nombre)],
            onSelected: (elegido) => setState(() => _cargo = elegido),
          ),
          for (final (controlador, nombre) in visibles)
            TextField(
              key: ValueKey(nombre),
              controller: controlador,
              textCapitalization: TextCapitalization.words,
              onSubmitted: (_) => guardar(),
              decoration: InputDecoration(labelText: nombre),
            ),
        ],
      );
    },
  );

  static String _ejemplo(Cargo? cargo) => switch (cargo) {
    null => 'El cargo dice qué tan grande es ese lugar.',
    Cargo.edil => 'Para un edil, su localidad.',
    Cargo.concejo || Cargo.alcaldia => 'Para este cargo, todo el municipio.',
    Cargo.asamblea || Cargo.gobernacion => 'Para este cargo, todo el departamento.',
  };
}
