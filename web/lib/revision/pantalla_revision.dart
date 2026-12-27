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
  const PantallaRevision({
    required this.api,
    required this.campanaId,
    required this.seleccion,
    this.malEscritas = false,
    super.key,
  });

  final Api api;
  final String campanaId;
  final Seleccion seleccion;

  /// Se ven las que el líder escribió mal, para corregirlas cuando averigüe el número. Si no, las dudosas.
  final bool malEscritas;

  @override
  Widget build(BuildContext context) => DatosCampana(
    api: api,
    campanaId: campanaId,
    construir: (campana, estructura, version, actualizar) {
      final totales = seleccion.totales(estructura);
      final situacion = malEscritas ? Situacion.malEscrita : Situacion.porRevisar;
      void ir(Seleccion nueva, {required bool malEscritas}) =>
          context.go(nueva.ruta(campanaId, 'revision', situacion: malEscritas ? Situacion.malEscrita : null));
      return Marco(
        api: api,
        version: version,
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
                child: Wrap(
                  spacing: 16,
                  runSpacing: 12,
                  crossAxisAlignment: WrapCrossAlignment.center,
                  children: [
                    _ElegirDeQuien(
                      estructura: estructura,
                      seleccion: seleccion,
                      situacion: situacion,
                      alElegir: (nueva) => ir(nueva, malEscritas: malEscritas),
                    ),
                    if (malEscritas || (totales?.malEscritos ?? 0) > 0)
                      SegmentedButton<bool>(
                        showSelectedIcon: false,
                        segments: const [
                          ButtonSegment(value: false, label: Text('Dudosas')),
                          ButtonSegment(value: true, label: Text('Mal escritas')),
                        ],
                        selected: {malEscritas},
                        onSelectionChanged: (elegidas) => ir(seleccion, malEscritas: elegidas.single),
                      ),
                  ],
                ),
              ),
            ),
            const Divider(),
            Expanded(
              child: totales == null || totales.de(situacion) == 0
                  ? Aviso(
                      icono: Icons.task_alt,
                      titulo: malEscritas ? 'No hay cédulas mal escritas aquí' : 'No hay nada por revisar aquí',
                      detalle: malEscritas
                          ? 'Aquí aparecen los números que en la hoja no pueden ser una cédula.'
                          : 'Cuando una foto o un audio deje dudas, el registro aparecerá en esta lista.',
                    )
                  : ColaDeRevision(
                      key: ValueKey((seleccion, situacion, version)),
                      api: api,
                      campana: campana,
                      seleccion: seleccion,
                      situacion: situacion,
                      total: totales.de(situacion),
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
  const _ElegirDeQuien({
    required this.estructura,
    required this.seleccion,
    required this.situacion,
    required this.alElegir,
  });

  final Estructura estructura;
  final Seleccion seleccion;

  /// Solo se ofrecen los que tienen registros así.
  final Situacion situacion;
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
      key: ValueKey((actual, situacion)),
      width: 340,
      label: const Text('De quién'),
      initialSelection: actual,
      enableFilter: true,
      requestFocusOnTap: true,
      menuHeight: 420,
      dropdownMenuEntries: [
        for (final (destino, nombre, totales) in opciones)
          if (totales.de(situacion) > 0 || destino == actual)
            DropdownMenuEntry(value: destino, label: nombre, trailingIcon: Text('${totales.de(situacion)}')),
      ],
      onSelected: (nueva) {
        if (nueva != null) alElegir(nueva);
      },
    );
  }
}
