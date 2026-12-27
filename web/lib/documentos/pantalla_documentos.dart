import 'package:go_router/go_router.dart';
import 'package:material_ui/material_ui.dart';

import '../comun/datos_campana.dart';
import '../comun/estados.dart';
import '../comun/marco.dart';
import '../datos/api.dart';
import '../datos/modelos.dart';
import '../resultados/seleccion.dart';
import 'documentos_recibidos.dart';
import 'formulario_carga.dart';

/// Los documentos que entregan los líderes: arriba se suben, abajo se ven los que ya llegaron.
class PantallaDocumentos extends StatefulWidget {
  const PantallaDocumentos({required this.api, required this.campanaId, required this.seleccion, super.key});

  final Api api;
  final String campanaId;
  final Seleccion seleccion;

  @override
  State<PantallaDocumentos> createState() => _PantallaDocumentosState();
}

class _PantallaDocumentosState extends State<PantallaDocumentos> {
  /// Sube cada vez que cambia algo, para volver a pedir la lista sin tocar el formulario.
  int _cambios = 0;

  void _refrescar() => setState(() => _cambios++);

  @override
  Widget build(BuildContext context) => DatosCampana(
    api: widget.api,
    campanaId: widget.campanaId,
    construir: (campana, estructura, version, actualizar) => Marco(
      api: widget.api,
      version: version,
      campana: campana,
      seccion: Seccion.documentos,
      seleccion: widget.seleccion,
      porRevisar: estructura.totales.porRevisar,
      alActualizar: () {
        actualizar();
        _refrescar();
      },
      cuerpo: estructura.porId.isEmpty
          ? Aviso(
              icono: Icons.group_outlined,
              titulo: 'Esta campaña todavía no tiene líderes',
              detalle: 'Cada documento es de un líder: hay que registrar al menos uno antes de subir.',
              accion: FilledButton(
                onPressed: () => context.go(const Seleccion.campana().ruta(campana.id, 'resultados')),
                child: const Text('Ir a agregarlo'),
              ),
            )
          : _cuerpo(context, campana, estructura),
    ),
  );

  Widget _cuerpo(BuildContext context, Campana campana, Estructura estructura) {
    final lider = estructura.porId[widget.seleccion.liderId];
    return SingleChildScrollView(
      padding: EdgeInsets.symmetric(
        horizontal: MediaQuery.sizeOf(context).width < anchoDeDosPaneles ? 16 : 32,
        vertical: 24,
      ),
      child: Align(
        alignment: Alignment.topLeft,
        child: ConstrainedBox(
          constraints: const BoxConstraints(maxWidth: 860),
          child: Column(
            crossAxisAlignment: CrossAxisAlignment.stretch,
            children: [
              if (campana.recibeCambios) ...[
                Text('Subir documentos', style: Theme.of(context).textTheme.headlineSmall),
                const SizedBox(height: 16),
                FormularioCarga(
                  api: widget.api,
                  campanaId: campana.id,
                  estructura: estructura,
                  lider: lider,
                  alElegirLider: (elegido) => context.go(Seleccion.lider(elegido.id).ruta(campana.id, 'documentos')),
                  alSubir: _refrescar,
                ),
                const SizedBox(height: 40),
              ],
              Wrap(
                alignment: WrapAlignment.spaceBetween,
                crossAxisAlignment: WrapCrossAlignment.center,
                children: [
                  Text(
                    lider == null ? 'Documentos de toda la campaña' : 'Documentos de ${lider.nombre}',
                    style: Theme.of(context).textTheme.titleMedium,
                  ),
                  if (lider != null)
                    TextButton(
                      onPressed: () => context.go(const Seleccion.campana().ruta(campana.id, 'documentos')),
                      child: const Text('Ver los de toda la campaña'),
                    ),
                ],
              ),
              const SizedBox(height: 8),
              DocumentosRecibidos(
                key: ValueKey(lider?.id),
                api: widget.api,
                campana: campana,
                liderId: lider?.id,
                cambios: _cambios,
              ),
            ],
          ),
        ),
      ),
    );
  }
}
