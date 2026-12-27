import 'package:go_router/go_router.dart';
import 'package:material_ui/material_ui.dart';

import '../alertas/panel_de_alertas.dart';
import '../comun/estados.dart';
import '../comun/pedir_nombre.dart';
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

  Future<void> _crear() async {
    final creada = await pedirNombre(
      context,
      titulo: 'Nueva campaña',
      detalle: 'El cargo y el candidato, por ejemplo "Edil - Eva Gil". Así se distingue de las demás.',
      accion: 'Crear',
      guardar: widget.api.crearCampana,
    );
    if (creada != null && mounted) context.go('/campanas/${creada.id}/resultados');
  }

  @override
  Widget build(BuildContext context) => Scaffold(
    body: Esperar(
      dato: _campanas,
      alReintentar: _recargar,
      construir: (context, campanas) {
        if (campanas.isEmpty) {
          return Aviso(
            icono: Icons.how_to_vote_outlined,
            titulo: 'Todavía no hay campañas',
            detalle: 'Cada candidato tiene la suya, y sus datos no se mezclan con los de otra.',
            accion: FilledButton(onPressed: _crear, child: const Text('Crear la primera')),
          );
        }
        return ListView(
          padding: const EdgeInsets.symmetric(horizontal: 16, vertical: 48),
          children: [
            Center(
              child: ConstrainedBox(
                constraints: const BoxConstraints(maxWidth: 720),
                child: Column(
                  crossAxisAlignment: CrossAxisAlignment.start,
                  children: [
                    PanelDeAlertas(api: widget.api),
                    const SizedBox(height: 24),
                    Wrap(
                      crossAxisAlignment: WrapCrossAlignment.center,
                      spacing: 16,
                      runSpacing: 8,
                      children: [
                        Text('Elige una campaña', style: Theme.of(context).textTheme.headlineSmall),
                        OutlinedButton.icon(
                          onPressed: _crear,
                          icon: const Icon(Icons.add, size: 18),
                          label: const Text('Nueva campaña'),
                        ),
                      ],
                    ),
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
