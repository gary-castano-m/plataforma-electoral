import 'package:material_ui/material_ui.dart';

import '../tema.dart';
import 'formatos.dart';

class CampoCedula extends StatelessWidget {
  const CampoCedula({required this.cedula, required this.alTerminar, this.foco, this.activo = true, super.key});

  final TextEditingController cedula;
  final VoidCallback alTerminar;
  final FocusNode? foco;
  final bool activo;

  @override
  Widget build(BuildContext context) => ListenableBuilder(
    listenable: cedula,
    builder: (context, _) => TextField(
      controller: cedula,
      focusNode: foco,
      enabled: activo,
      autofocus: true,
      // Si no se acepta, el foco vuelve aquí: seleccionarlo todo haría que la siguiente tecla borrara lo escrito.
      selectAllOnFocus: false,
      keyboardType: TextInputType.number,
      onEditingComplete: alTerminar,
      style: const TextStyle(fontSize: 18, letterSpacing: 1, fontFeatures: cifrasAlineadas),
      decoration: InputDecoration(
        labelText: 'Cédula',
        // Contar dígitos a ojo es donde más se falla.
        helperText: contar(RegExp(r'\d').allMatches(cedula.text).length, 'dígito', 'dígitos'),
      ),
    ),
  );
}
