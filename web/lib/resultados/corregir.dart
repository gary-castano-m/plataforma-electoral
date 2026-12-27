import 'package:material_ui/material_ui.dart';

import '../comun/campo_cedula.dart';
import '../comun/dialogo_de_guardar.dart';
import '../datos/api.dart';
import '../datos/modelos.dart';
import '../revision/hoja.dart';

/// Corrige un registro ya confirmado que se leyó mal. Devuelve cómo quedó, o `null` si la persona cancela.
Future<Apoyo?> corregirRegistro(BuildContext context, Api api, String campanaId, Apoyo apoyo) => showDialog<Apoyo>(
  context: context,
  builder: (_) => _DialogoCorregir(api: api, campanaId: campanaId, apoyo: apoyo),
);

class _DialogoCorregir extends StatefulWidget {
  const _DialogoCorregir({required this.api, required this.campanaId, required this.apoyo});

  final Api api;
  final String campanaId;
  final Apoyo apoyo;

  @override
  State<_DialogoCorregir> createState() => _DialogoCorregirState();
}

class _DialogoCorregirState extends State<_DialogoCorregir> {
  late final _cedula = TextEditingController(text: widget.apoyo.cedula);
  late final _nombre = TextEditingController(text: widget.apoyo.nombre);
  late final _celular = TextEditingController(text: widget.apoyo.celular);
  late final _puesto = TextEditingController(text: widget.apoyo.puestoReportado);

  @override
  void dispose() {
    for (final campo in [_cedula, _nombre, _celular, _puesto]) {
      campo.dispose();
    }
    super.dispose();
  }

  @override
  Widget build(BuildContext context) {
    final hoja = Hoja.de(widget.api, widget.campanaId, widget.apoyo);
    return DialogoDeGuardar<Apoyo>(
      titulo: 'Corregir el registro',
      detalle:
          'Escribe lo que dice la hoja. Si cambias la cédula, hay que consultarla otra vez en la Registraduría, '
          'porque es la de otra persona.',
      accion: 'Guardar',
      guardar: () => widget.api.corregir(
        widget.campanaId,
        widget.apoyo.id,
        cedula: _cedula.text,
        nombre: _nombre.text,
        celular: _celular.text,
        puestoReportado: _puesto.text,
      ),
      campos: (guardar) => [
        if (hoja != null)
          Align(
            alignment: Alignment.centerLeft,
            child: OutlinedButton.icon(
              onPressed: hoja.abrirAparte,
              icon: Icon(hoja.seVeEnElNavegador ? Icons.open_in_new : Icons.download_outlined, size: 18),
              label: Text(hoja.seVeEnElNavegador ? 'Ver la hoja' : 'Descargar el documento'),
            ),
          ),
        CampoCedula(cedula: _cedula, alTerminar: guardar),
        for (final (controlador, nombre) in [
          (_nombre, 'Nombre'),
          (_celular, 'Celular (opcional)'),
          (_puesto, 'Puesto de votación que escribió (opcional)'),
        ])
          TextField(
            controller: controlador,
            onSubmitted: (_) => guardar(),
            decoration: InputDecoration(labelText: nombre),
          ),
      ],
    );
  }
}
