import 'package:go_router/go_router.dart';
import 'package:material_ui/material_ui.dart';

import '../datos/api.dart';
import '../tema.dart';
import 'vigilar_alertas.dart';

/// El aviso dentro de una campaña. Solo dice cuántas hay: esa pantalla la puede estar viendo un candidato, y los
/// nombres le revelarían datos de su rival. El detalle está en la entrada.
class BotonDeAlertas extends StatelessWidget {
  const BotonDeAlertas({required this.api, required this.version, super.key});

  final Api api;
  final int version;

  @override
  Widget build(BuildContext context) => VigilarAlertas(
    api: api,
    version: version,
    construir: (alertas, _, _) => alertas == null || alertas.isEmpty
        ? const SizedBox.shrink()
        : FilledButton.icon(
            // El borde la separa de la barra cuando el partido también es rojo.
            style: FilledButton.styleFrom(
              backgroundColor: Colores.alerta,
              side: const BorderSide(color: Colores.papel, width: 2),
            ),
            onPressed: () => context.go('/'),
            icon: const Icon(Icons.warning_rounded, size: 18),
            label: Text(alertas.length == 1 ? '1 alerta' : '${alertas.length} alertas'),
          ),
  );
}
