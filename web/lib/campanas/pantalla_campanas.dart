import 'package:go_router/go_router.dart';
import 'package:material_ui/material_ui.dart';

import '../comun/estados.dart';
import '../datos/api.dart';
import '../datos/modelos.dart';
import '../tema.dart';

/// La entrada: se elige con qué campaña trabajar. Todo lo demás pasa dentro de una sola.
class PantallaCampanas extends StatefulWidget {
  const PantallaCampanas({required this.api, super.key});

  final Api api;

  @override
  State<PantallaCampanas> createState() => _PantallaCampanasState();
}

class _PantallaCampanasState extends State<PantallaCampanas> {
  late Future<List<Campana>> _campanas = widget.api.campanas();

  void _recargar() => setState(() {
    _campanas = widget.api.campanas();
  });

  @override
  Widget build(BuildContext context) => Scaffold(
    body: Esperar(
      dato: _campanas,
      alReintentar: _recargar,
      construir: (context, campanas) {
        if (campanas.isEmpty) {
          return const Aviso(
            icono: Icons.how_to_vote_outlined,
            titulo: 'Todavía no hay campañas',
            detalle: 'Crea la primera desde la página del backend, en http://localhost:8090.',
          );
        }
        return ListView(
          padding: const EdgeInsets.symmetric(horizontal: 16, vertical: 48),
          children: [
            Center(
              child: ConstrainedBox(
                constraints: const BoxConstraints(maxWidth: 560),
                child: Column(
                  crossAxisAlignment: CrossAxisAlignment.start,
                  children: [
                    Text('Elige una campaña', style: Theme.of(context).textTheme.headlineSmall),
                    const SizedBox(height: 16),
                    Material(
                      color: Colores.papel,
                      clipBehavior: Clip.antiAlias,
                      shape: RoundedRectangleBorder(
                        side: const BorderSide(color: Colores.linea),
                        borderRadius: BorderRadius.circular(8),
                      ),
                      child: Column(
                        children: [
                          for (final (i, campana) in campanas.indexed) ...[
                            if (i > 0) const Divider(),
                            ListTile(
                              title: Text(campana.nombre),
                              subtitle: campana.recibeCambios ? null : Text('Está ${campana.estado.name}'),
                              trailing: const Icon(Icons.chevron_right),
                              onTap: () => context.go('/campanas/${campana.id}/resultados'),
                            ),
                          ],
                        ],
                      ),
                    ),
                  ],
                ),
              ),
            ),
          ],
        );
      },
    ),
  );
}
