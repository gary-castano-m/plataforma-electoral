import 'package:material_ui/material_ui.dart';

import '../comun/estados.dart';
import '../comun/formatos.dart';
import '../comun/marco.dart';
import '../datos/api.dart';
import '../datos/modelos.dart';
import '../resultados/seleccion.dart';
import '../tema.dart';
import 'formulario_revision.dart';
import 'hoja.dart';

/// Los pendientes en fila. Al resolver uno se abre el siguiente, sin volver a la lista.
class ColaDeRevision extends StatefulWidget {
  const ColaDeRevision({
    required this.api,
    required this.campana,
    required this.seleccion,
    required this.situacion,
    required this.total,
    required this.alActualizar,
    super.key,
  });

  final Api api;
  final Campana campana;
  final Seleccion seleccion;
  final Situacion situacion;
  final int total;
  final VoidCallback alActualizar;

  @override
  State<ColaDeRevision> createState() => _ColaDeRevisionState();
}

class _ColaDeRevisionState extends State<ColaDeRevision> {
  /// Desde aquí caben la lista, el formulario y la hoja.
  static const _anchoConHoja = 1200.0;

  late Future<List<Apoyo>> _pendientes = _pedir();
  final _resueltos = <String>{};
  String? _elegido;

  Future<List<Apoyo>> _pedir() =>
      widget.api.apoyos(widget.campana.id, widget.seleccion.filtro(situacion: widget.situacion));

  void _alResolver(Apoyo resuelto, List<Apoyo> quedaban) {
    final posicion = quedaban.indexWhere((a) => a.id == resuelto.id);
    final siguiente = quedaban.elementAtOrNull(posicion + 1) ?? (posicion > 0 ? quedaban[posicion - 1] : null);
    if (siguiente == null) {
      // Se acabó esta tanda. Actualizar trae la próxima, si hay más, y corrige los totales.
      widget.alActualizar();
      return;
    }
    setState(() {
      _resueltos.add(resuelto.id);
      _elegido = siguiente.id;
    });
  }

  @override
  Widget build(BuildContext context) => Esperar(
    dato: _pendientes,
    alReintentar: () => setState(() {
      _pendientes = _pedir();
    }),
    construir: (context, todos) {
      final quedan = todos.where((a) => !_resueltos.contains(a.id)).toList();
      if (quedan.isEmpty) {
        return Aviso(
          icono: Icons.task_alt,
          titulo: 'Ya no queda nada por revisar aquí',
          detalle: 'Puede que alguien más lo haya revisado.',
          accion: FilledButton(onPressed: widget.alActualizar, child: const Text('Actualizar')),
        );
      }
      final actual = quedan.firstWhere((a) => a.id == _elegido, orElse: () => quedan.first);
      final hoja = Hoja.de(widget.api, widget.campana.id, actual);
      return LayoutBuilder(
        builder: (context, medidas) {
          final hojaAlLado = medidas.maxWidth >= _anchoConHoja && (hoja?.seVeEnElNavegador ?? false);
          final formulario = FormularioRevision(
            key: ValueKey(actual.id),
            api: widget.api,
            campana: widget.campana,
            apoyo: actual,
            hoja: hojaAlLado ? null : hoja,
            alResolver: () => _alResolver(actual, quedan),
          );
          final titulo = Padding(
            padding: const EdgeInsets.fromLTRB(16, 12, 16, 8),
            child: Text(
              'Faltan ${cifra(widget.total - _resueltos.length)}',
              style: Theme.of(context).textTheme.titleSmall,
            ),
          );
          if (medidas.maxWidth < anchoDeDosPaneles) {
            final posicion = quedan.indexOf(actual);
            return Column(
              crossAxisAlignment: CrossAxisAlignment.stretch,
              children: [
                Row(
                  children: [
                    Expanded(child: titulo),
                    IconButton(
                      tooltip: 'Anterior',
                      onPressed: posicion == 0 ? null : () => setState(() => _elegido = quedan[posicion - 1].id),
                      icon: const Icon(Icons.chevron_left),
                    ),
                    IconButton(
                      tooltip: 'Siguiente',
                      onPressed: posicion == quedan.length - 1
                          ? null
                          : () => setState(() => _elegido = quedan[posicion + 1].id),
                      icon: const Icon(Icons.chevron_right),
                    ),
                  ],
                ),
                Expanded(child: formulario),
              ],
            );
          }
          return Row(
            crossAxisAlignment: CrossAxisAlignment.stretch,
            children: [
              SizedBox(
                width: 320,
                child: Material(
                  color: Colores.papel,
                  child: Column(
                    crossAxisAlignment: CrossAxisAlignment.stretch,
                    children: [
                      titulo,
                      Expanded(
                        child: ListView(
                          children: [
                            for (final apoyo in quedan)
                              ListTile(
                                selected: apoyo.id == actual.id,
                                selectedTileColor: Colores.acentoSuave,
                                title: Text(apoyo.nombre ?? 'Nombre sin leer'),
                                subtitle: Text(
                                  '${apoyo.cedulaLeida.trim().isEmpty ? 'Cédula sin leer' : apoyo.cedulaLeida}\n'
                                  '${apoyo.entregadoPor}',
                                ),
                                isThreeLine: true,
                                onTap: () => setState(() => _elegido = apoyo.id),
                              ),
                          ],
                        ),
                      ),
                    ],
                  ),
                ),
              ),
              const VerticalDivider(width: 1),
              if (hojaAlLado) ...[
                SizedBox(width: 440, child: formulario),
                const VerticalDivider(width: 1),
                Expanded(child: PanelDeLaHoja(hoja: hoja!)),
              ] else
                Expanded(child: formulario),
            ],
          );
        },
      );
    },
  );
}
