import 'package:material_ui/material_ui.dart';
import 'package:url_launcher/url_launcher.dart';

import '../comun/estados.dart';
import '../comun/formatos.dart';
import '../comun/pedir_motivo.dart';
import '../datos/api.dart';
import '../datos/modelos.dart';
import '../presentacion/presentacion.dart';
import '../sesion/sesion.dart';
import '../tema.dart';
import 'dialogo_asignar.dart';

/// Los que ya llegaron, agrupados por entrega: lo que un líder trajo un mismo día.
class DocumentosRecibidos extends StatefulWidget {
  const DocumentosRecibidos({
    required this.api,
    required this.campana,
    required this.liderId,
    required this.cambios,
    super.key,
  });

  final Api api;
  final Campana campana;

  /// `null` para los de toda la campaña.
  final String? liderId;

  /// Cuando cambia, se vuelve a pedir la lista.
  final int cambios;

  @override
  State<DocumentosRecibidos> createState() => _DocumentosRecibidosState();
}

class _DocumentosRecibidosState extends State<DocumentosRecibidos> {
  int _pagina = 0;
  late Future<List<Documento>> _documentos = _pedir();

  Future<List<Documento>> _pedir() =>
      widget.api.documentos(widget.campana.id, liderId: widget.liderId, pagina: _pagina);

  void _irA(int pagina) => setState(() {
    _pagina = pagina;
    _documentos = _pedir();
  });

  @override
  void didUpdateWidget(DocumentosRecibidos anterior) {
    super.didUpdateWidget(anterior);
    if (anterior.cambios != widget.cambios) {
      _pagina = 0;
      _documentos = _pedir();
    }
  }

  Future<void> _retirar(Documento documento) async {
    final mensajes = ScaffoldMessenger.of(context);
    final motivo = await pedirMotivo(
      context,
      titulo: '¿Retirar ${documento.nombre}?',
      consecuencia: documento.estado == EstadoDocumento.leido
          ? 'Todos los registros que salieron de este documento dejarán de contar, y cada uno dirá por qué. '
                'No se puede deshacer.'
          : 'No se leerán sus registros. En la lista queda como retirado, con el motivo.',
      ejemplo: 'Era de otro líder',
      accion: 'Retirar',
    );
    if (motivo == null) return;
    try {
      await widget.api.retirarDocumento(widget.campana.id, documento.id, motivo: motivo);
      if (mounted) _irA(_pagina);
    } on ErrorDeApi catch (error) {
      mensajes.showSnackBar(SnackBar(content: Text(error.mensaje)));
    }
  }

  Future<void> _asignar(Documento documento) async {
    final mensajes = ScaffoldMessenger.of(context);
    try {
      final opciones = await widget.api.campanasParaAsignar(widget.campana.id, documento.id);
      if (!mounted) return;
      final destino = await asignarAOtraCampana(context, widget.api, widget.campana.id, documento, opciones);
      if (destino != null) {
        mensajes.showSnackBar(SnackBar(content: Text('${documento.nombre} quedó también en $destino.')));
      }
    } on ErrorDeApi catch (error) {
      mensajes.showSnackBar(SnackBar(content: Text(error.mensaje)));
    }
  }

  @override
  Widget build(BuildContext context) => Esperar(
    dato: _documentos,
    alReintentar: () => _irA(_pagina),
    construir: (context, documentos) {
      if (documentos.isEmpty && _pagina == 0) {
        return const Padding(padding: EdgeInsets.symmetric(vertical: 16), child: Text('Todavía no hay documentos.'));
      }
      final hayMas = documentos.length == Api.registrosPorPagina;
      return Column(
        crossAxisAlignment: CrossAxisAlignment.stretch,
        children: [
          for (final (i, documento) in documentos.indexed) ...[
            if (i == 0 || !_mismaEntrega(documentos[i - 1], documento)) _encabezado(context, documento),
            const Divider(),
            _renglon(context, documento),
          ],
          if (_pagina > 0 || hayMas)
            Row(
              mainAxisAlignment: MainAxisAlignment.end,
              children: [
                TextButton(
                  onPressed: _pagina == 0 ? null : () => _irA(_pagina - 1),
                  child: const Text('Más recientes'),
                ),
                TextButton(onPressed: hayMas ? () => _irA(_pagina + 1) : null, child: const Text('Más antiguos')),
              ],
            ),
        ],
      );
    },
  );

  static bool _mismaEntrega(Documento a, Documento b) =>
      a.liderId == b.liderId && a.entregadoEl == b.entregadoEl && a.recibidoPor == b.recibidoPor;

  Widget _encabezado(BuildContext context, Documento documento) => Padding(
    padding: const EdgeInsets.only(top: 20, bottom: 8),
    child: Text(
      '${documento.entregadoPor}, ${dia(documento.entregadoEl)}'
      '${documento.recibidoPor == null ? '' : '. Lo recibió ${documento.recibidoPor}'}',
      style: Theme.of(context).textTheme.titleSmall,
    ),
  );

  Widget _renglon(BuildContext context, Documento documento) {
    final textos = Theme.of(context).textTheme;
    final (icono, estado) = switch (documento.estado) {
      EstadoDocumento.porLeer => (Icons.schedule, 'Por leer'),
      EstadoDocumento.leido => (Icons.task_alt, 'Leído'),
      EstadoDocumento.repetido => (Icons.copy_all_outlined, 'Repetido'),
      EstadoDocumento.retirado => (Icons.delete_outline, 'Retirado'),
      EstadoDocumento.desconocido => (Icons.help_outline, 'Otro estado'),
    };
    return Padding(
      padding: const EdgeInsets.symmetric(vertical: 8),
      child: Row(
        children: [
          Icon(icono, size: 20, color: Colores.tintaSuave),
          const SizedBox(width: 12),
          Expanded(
            child: Column(
              crossAxisAlignment: CrossAxisAlignment.start,
              children: [
                Text.rich(
                  TextSpan(
                    children: [
                      TextSpan(text: documento.nombre, style: textos.titleSmall),
                      TextSpan(text: '  ${peso(documento.tamano)}', style: textos.bodySmall),
                    ],
                  ),
                ),
                Text.rich(
                  TextSpan(
                    children: [
                      TextSpan(
                        text: '$estado. ',
                        style: const TextStyle(fontWeight: FontWeight.w600),
                      ),
                      TextSpan(text: documento.explicacion),
                    ],
                  ),
                  style: textos.bodySmall,
                ),
              ],
            ),
          ),
          IconButton(
            tooltip: 'Abrir ${documento.nombre}',
            onPressed: () =>
                launchUrl(widget.api.archivo(widget.campana.id, documento.id), webOnlyWindowName: '_blank'),
            icon: const Icon(Icons.open_in_new, size: 20),
          ),
          if (documento.estado != EstadoDocumento.retirado &&
              widget.campana.recibeCambios &&
              Sesion.de(context).puede(Permiso.procesar)) ...[
            if (Presentacion.de(context).campanaId == null)
              IconButton(
                tooltip: 'Asignar ${documento.nombre} a otra campaña',
                onPressed: () => _asignar(documento),
                icon: const Icon(Icons.call_split, size: 20),
              ),
            IconButton(
              tooltip: 'Retirar ${documento.nombre}',
              onPressed: () => _retirar(documento),
              icon: const Icon(Icons.delete_outline, size: 20),
            ),
          ],
        ],
      ),
    );
  }
}
