import 'package:go_router/go_router.dart';
import 'package:material_ui/material_ui.dart';

import '../comun/datos_campana.dart';
import '../comun/estados.dart';
import '../comun/marco.dart';
import '../datos/api.dart';
import '../datos/modelos.dart';
import '../resultados/seleccion.dart';
import '../tema.dart';
import 'cola_de_revision.dart';

/// Los registros dudosos: una persona compara lo que se leyó con la hoja y decide.
class PantallaRevision extends StatelessWidget {
  const PantallaRevision({required this.api, required this.campanaId, required this.seleccion, super.key});

  final Api api;
  final String campanaId;
  final Seleccion seleccion;

  @override
  Widget build(BuildContext context) => DatosCampana(
    api: api,
    campanaId: campanaId,
    construir: (campana, estructura, version, actualizar) {
      final totales = seleccion.totales(estructura);
      return Marco(
        campana: campana,
        seccion: Seccion.revision,
        seleccion: seleccion,
        // Aquí la cuenta la lleva la cola, que baja con cada uno que se resuelve.
        porRevisar: 0,
        alActualizar: actualizar,
        cuerpo: Column(
          crossAxisAlignment: CrossAxisAlignment.stretch,
          children: [
            Material(
              color: Colores.papel,
              child: Padding(
                padding: const EdgeInsets.fromLTRB(16, 12, 16, 12),
                child: Align(
                  alignment: Alignment.centerLeft,
                  child: _ElegirDeQuien(
                    estructura: estructura,
                    seleccion: seleccion,
                    alElegir: (nueva) => context.go(nueva.ruta(campanaId, 'revision')),
                  ),
                ),
              ),
            ),
            const Divider(),
            Expanded(
              child: totales == null || totales.porRevisar == 0
                  ? const Aviso(
                      icono: Icons.task_alt,
                      titulo: 'No hay nada por revisar aquí',
                      detalle: 'Cuando una foto o un audio deje dudas, el registro aparecerá en esta lista.',
                    )
                  : ColaDeRevision(
                      key: ValueKey((seleccion, version)),
                      api: api,
                      campana: campana,
                      seleccion: seleccion,
                      total: totales.porRevisar,
                      alActualizar: actualizar,
                    ),
            ),
          ],
        ),
      );
    },
  );
}

class _ElegirDeQuien extends StatelessWidget {
  const _ElegirDeQuien({required this.estructura, required this.seleccion, required this.alElegir});

  final Estructura estructura;
  final Seleccion seleccion;
  final ValueChanged<Seleccion> alElegir;

  @override
  Widget build(BuildContext context) {
    final opciones = [
      (const Seleccion.campana(), 'Toda la campaña', estructura.totales),
      for (final g in estructura.grupos) (Seleccion.grupo(g.id), 'Grupo ${g.nombre}', g.totales),
      for (final l in estructura.porId.values) ...[
        (Seleccion.lider(l.id), l.tieneSublideres ? '${l.nombre} y su gente' : l.nombre, l.conSublideres),
        if (l.tieneSublideres) (Seleccion.lider(l.id, vista: Vista.individual), 'Solo ${l.nombre}', l.propio),
      ],
    ];
    // La vista individual de quien no tiene sublíderes es la misma que la grupal.
    final lider = estructura.porId[seleccion.liderId];
    final actual = lider != null && !lider.tieneSublideres ? Seleccion.lider(lider.id) : seleccion;
    return DropdownMenu<Seleccion>(
      key: ValueKey(actual),
      width: 340,
      label: const Text('De quién'),
      initialSelection: actual,
      enableFilter: true,
      requestFocusOnTap: true,
      menuHeight: 420,
      dropdownMenuEntries: [
        for (final (destino, nombre, totales) in opciones)
          if (totales.porRevisar > 0 || destino == actual)
            DropdownMenuEntry(value: destino, label: nombre, trailingIcon: Text('${totales.porRevisar}')),
      ],
      onSelected: (nueva) {
        if (nueva != null) alElegir(nueva);
      },
    );
  }
}
