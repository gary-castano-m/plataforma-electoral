import 'package:material_ui/material_ui.dart';
import 'package:url_launcher/url_launcher.dart';

import '../comun/estados.dart';
import '../datos/api.dart';
import '../datos/modelos.dart';
import '../tema.dart';
import 'visor_de_pruebas.dart' if (dart.library.js_interop) 'visor_web.dart';

/// El documento del que salió un registro.
class Hoja {
  const Hoja._(this.direccion, this.procedencia);

  /// `null` si el registro no salió de un documento subido.
  static Hoja? de(Api api, String campanaId, Apoyo apoyo) {
    final documentoId = apoyo.documentoId;
    if (documentoId == null) return null;
    final direccion = api.archivo(campanaId, documentoId);
    final hoja = apoyo.procedencia.hoja;
    // El visor de PDF del navegador entiende esto: abre en esa hoja, a lo ancho y sin las miniaturas al lado.
    final enSuHoja = _extension(apoyo.procedencia) == 'pdf' && hoja != null;
    return Hoja._(
      enSuHoja ? direccion.replace(fragment: 'page=$hoja&view=FitH&navpanes=0') : direccion,
      apoyo.procedencia,
    );
  }

  final Uri direccion;
  final Procedencia procedencia;

  bool get esFoto => const {'jpg', 'jpeg', 'png', 'webp'}.contains(_extension(procedencia));

  /// Un Word o un Excel no lo muestra el navegador: se descarga.
  bool get seVeEnElNavegador => esFoto || _extension(procedencia) == 'pdf';

  Future<void> abrirAparte() => launchUrl(direccion, webOnlyWindowName: '_blank');

  static String? _extension(Procedencia p) => p.archivo?.split('.').last.toLowerCase();
}

/// La hoja a la vista mientras se corrige, para no ir y volver entre dos pestañas.
class PanelDeLaHoja extends StatelessWidget {
  const PanelDeLaHoja({required this.hoja, super.key});

  final Hoja hoja;

  @override
  Widget build(BuildContext context) {
    final textos = Theme.of(context).textTheme;
    final Procedencia(hoja: numero, :renglon) = hoja.procedencia;
    final donde = [if (numero != null) 'hoja $numero', if (renglon != null) 'renglón $renglon'].join(', ');
    return Column(
      crossAxisAlignment: CrossAxisAlignment.stretch,
      children: [
        Material(
          color: Colores.papel,
          child: Padding(
            padding: const EdgeInsets.fromLTRB(16, 8, 8, 8),
            child: Row(
              children: [
                Expanded(
                  child: Column(
                    crossAxisAlignment: CrossAxisAlignment.start,
                    children: [
                      Text(hoja.procedencia.archivo ?? 'Documento', style: textos.titleSmall),
                      if (donde.isNotEmpty) Text('Búscalo en: $donde', style: textos.bodySmall),
                      if (hoja.esFoto) Text('Acércala con la rueda del mouse.', style: textos.bodySmall),
                    ],
                  ),
                ),
                IconButton(
                  tooltip: 'Abrir en otra pestaña',
                  onPressed: hoja.abrirAparte,
                  icon: const Icon(Icons.open_in_new, size: 20),
                ),
              ],
            ),
          ),
        ),
        const Divider(),
        // Dos registros de la misma hoja comparten visor: no se recarga ni se pierde el zoom.
        Expanded(
          child: KeyedSubtree(
            key: ValueKey(hoja.direccion),
            child: hoja.esFoto ? _Foto(hoja.direccion) : visor(hoja.direccion),
          ),
        ),
      ],
    );
  }
}

/// Empieza completa, al ancho del panel, para que se vean el nombre y la cédula al tiempo.
class _Foto extends StatelessWidget {
  const _Foto(this.direccion);

  final Uri direccion;

  @override
  Widget build(BuildContext context) => InteractiveViewer(
    maxScale: 8,
    child: Align(
      alignment: Alignment.topCenter,
      child: Image.network(
        '$direccion',
        semanticLabel: 'La hoja',
        filterQuality: FilterQuality.medium,
        loadingBuilder: (_, foto, avance) => avance == null ? foto : const Cargando(),
        errorBuilder: (_, _, _) => const Padding(
          padding: EdgeInsets.all(24),
          child: Text('No se pudo mostrar la hoja. Ábrela en otra pestaña.'),
        ),
      ),
    ),
  );
}
