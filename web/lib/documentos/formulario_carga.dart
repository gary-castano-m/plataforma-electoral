import 'package:desktop_drop/desktop_drop.dart';
import 'package:file_selector/file_selector.dart';
import 'package:material_ui/material_ui.dart';

import '../comun/formatos.dart';
import '../datos/api.dart';
import '../datos/modelos.dart';
import '../lideres/buscar_lider.dart';
import '../lideres/dialogo_lider.dart';
import '../sesion/sesion.dart';
import '../tema.dart';

/// Un archivo elegido que todavía no se ha guardado.
class _Pendiente {
  _Pendiente(this.archivo, this.tamano);

  final XFile archivo;
  final int tamano;

  /// Por qué no se pudo guardar, si ya se intentó.
  String? error;
}

/// Se elige de quién son, qué día los entregó y cuáles archivos. Nada se envía hasta tocar "Subir": así se
/// alcanza a corregir si el líder no era el correcto.
class FormularioCarga extends StatefulWidget {
  const FormularioCarga({
    required this.api,
    required this.campanaId,
    required this.estructura,
    required this.lider,
    required this.alElegirLider,
    required this.alCambiarLideres,
    required this.alSubir,
    super.key,
  });

  final Api api;
  final String campanaId;
  final Estructura estructura;

  /// `null` si todavía no se ha elegido.
  final Lider? lider;

  /// Recibe el id, o `null` para buscar a otro.
  final ValueChanged<String?> alElegirLider;

  /// Se inscribió a alguien o cambiaron sus datos.
  final VoidCallback alCambiarLideres;
  final VoidCallback alSubir;

  @override
  State<FormularioCarga> createState() => _FormularioCargaState();
}

class _FormularioCargaState extends State<FormularioCarga> {
  // El backend rechaza lo que pase de aquí. Se comprueba antes para no hacer esperar un envío que va a fallar.
  static const _tamanoMaximo = 30 * 1024 * 1024;

  final _pendientes = <_Pendiente>[];
  DateTime _entregadoEl = DateUtils.dateOnly(DateTime.now());
  final _recibidoPor = TextEditingController();
  bool _encima = false;
  _Pendiente? _subiendo;

  bool get _ocupado => _subiendo != null;

  @override
  void dispose() {
    _recibidoPor.dispose();
    super.dispose();
  }

  Future<void> _agregar(Iterable<XFile> archivos) async {
    for (final archivo in archivos) {
      final pendiente = _Pendiente(archivo, await archivo.length());
      if (pendiente.tamano > _tamanoMaximo) {
        pendiente.error = 'Pasa de 30 MB. Divídelo en partes y súbelas por separado.';
      }
      if (!mounted) return;
      setState(() => _pendientes.add(pendiente));
    }
  }

  Future<void> _elegirArchivos() async => _agregar(
    await openFiles(
      acceptedTypeGroups: const [
        XTypeGroup(
          label: 'Listados',
          extensions: ['pdf', 'jpg', 'jpeg', 'png', 'webp', 'bmp', 'tif', 'tiff', 'docx', 'xlsx', 'csv', 'txt'],
        ),
      ],
    ),
  );

  Future<void> _elegirFecha() async {
    final elegida = await showDatePicker(
      context: context,
      initialDate: _entregadoEl,
      firstDate: DateTime(2020),
      lastDate: DateTime.now(),
      helpText: 'Día en que los entregó',
    );
    if (elegida != null && mounted) setState(() => _entregadoEl = elegida);
  }

  Future<void> _subir(Lider lider) async {
    final mensajes = ScaffoldMessenger.of(context);
    final fecha = _entregadoEl;
    var guardados = 0;
    var repetidos = 0;
    // De a uno: si uno falla, los demás siguen, y se sabe exactamente cuál fue.
    for (final pendiente in _pendientes.where((p) => p.tamano <= _tamanoMaximo).toList()) {
      setState(() {
        _subiendo = pendiente;
        pendiente.error = null;
      });
      String? error;
      try {
        final documento = await widget.api.subirDocumento(
          widget.campanaId,
          lider.id,
          nombre: pendiente.archivo.name,
          entregadoEl: fecha,
          recibidoPor: _recibidoPor.text,
          contenido: await pendiente.archivo.readAsBytes(),
        );
        documento.estado == EstadoDocumento.repetido ? repetidos++ : guardados++;
      } on ErrorDeApi catch (e) {
        error = e.mensaje;
      } on Exception {
        // El navegador pierde el acceso si el archivo se movió o se borró después de elegirlo.
        error = 'No se pudo abrir el archivo. Quítalo y elígelo otra vez.';
      }
      if (!mounted) return;
      setState(() {
        pendiente.error = error;
        if (error == null) _pendientes.remove(pendiente);
      });
    }
    setState(() => _subiendo = null);
    if (guardados + repetidos == 0) return;
    mensajes
      ..hideCurrentSnackBar()
      ..showSnackBar(
        SnackBar(
          content: Text(
            [
              if (guardados > 0)
                '${contar(guardados, 'documento guardado', 'documentos guardados')} de ${lider.nombre}.',
              if (repetidos > 0)
                '${contar(repetidos, 'ya lo había entregado', 'ya los había entregado')} y no se ${repetidos == 1 ? 'lee' : 'leen'} otra vez.',
            ].join(' '),
          ),
        ),
      );
    widget.alSubir();
  }

  static Iterable<XFile> _sinCarpetas(Iterable<DropItem> soltados) sync* {
    for (final soltado in soltados) {
      if (soltado is DropItemDirectory) {
        yield* _sinCarpetas(soltado.children);
      } else {
        yield soltado;
      }
    }
  }

  @override
  Widget build(BuildContext context) {
    final textos = Theme.of(context).textTheme;
    final lider = widget.lider;
    final porSubir = _pendientes.where((p) => p.tamano <= _tamanoMaximo).length;
    return Column(
      crossAxisAlignment: CrossAxisAlignment.start,
      children: [
        if (lider == null)
          BuscarLider(
            api: widget.api,
            campanaId: widget.campanaId,
            estructura: widget.estructura,
            alElegir: widget.alElegirLider,
            alInscribir: (id) {
              widget.alCambiarLideres();
              widget.alElegirLider(id);
            },
          )
        else
          _quienEntrega(context, lider),
        const SizedBox(height: 20),
        Wrap(
          spacing: 16,
          runSpacing: 16,
          children: [
            SizedBox(
              // La misma altura del campo de al lado, que en computador es más bajo que en celular.
              height: 56 + Theme.of(context).visualDensity.baseSizeAdjustment.dy,
              child: OutlinedButton.icon(
                onPressed: _ocupado ? null : _elegirFecha,
                icon: const Icon(Icons.event_outlined, size: 20),
                label: Text('Los entregó el ${dia(_entregadoEl)}'),
              ),
            ),
            // El asistente del candidato sube lo que él mismo recibió, y el backend ya sabe quién es.
            if (!Sesion.de(context).deUnaSolaCampana)
              SizedBox(
                width: 260,
                child: TextField(
                  controller: _recibidoPor,
                  enabled: !_ocupado,
                  textCapitalization: TextCapitalization.words,
                  decoration: const InputDecoration(labelText: 'Quién lo recibe (opcional)'),
                ),
              ),
          ],
        ),
        const SizedBox(height: 8),
        Text(
          'La fecha importa: si dos líderes traen a la misma persona, cuenta para el que la entregó primero.',
          style: textos.bodySmall,
        ),
        const SizedBox(height: 16),
        DropTarget(
          enable: !_ocupado,
          onDragEntered: (_) => setState(() => _encima = true),
          onDragExited: (_) => setState(() => _encima = false),
          onDragDone: (soltado) {
            setState(() => _encima = false);
            _agregar(_sinCarpetas(soltado.files));
          },
          child: Container(
            width: double.infinity,
            padding: const EdgeInsets.symmetric(horizontal: 16, vertical: 28),
            decoration: BoxDecoration(
              color: _encima ? Colores.acentoSuave : Colores.papel,
              border: Border.all(
                color: _encima ? Theme.of(context).colorScheme.primary : Colores.linea,
                width: _encima ? 2 : 1,
              ),
              borderRadius: BorderRadius.circular(8),
            ),
            child: Column(
              spacing: 12,
              children: [
                const Text('Arrastra aquí los archivos o carpetas', textAlign: TextAlign.center),
                OutlinedButton(onPressed: _ocupado ? null : _elegirArchivos, child: const Text('Elegir archivos')),
                Text(
                  'PDF, fotos (JPG, PNG), Word, Excel o texto, de máximo 30 MB cada uno.',
                  style: textos.bodySmall,
                  textAlign: TextAlign.center,
                ),
              ],
            ),
          ),
        ),
        for (final pendiente in _pendientes) _renglon(context, pendiente),
        if (_pendientes.isNotEmpty) ...[
          const SizedBox(height: 16),
          Wrap(
            crossAxisAlignment: WrapCrossAlignment.center,
            spacing: 16,
            runSpacing: 8,
            children: [
              FilledButton(
                onPressed: lider == null || _ocupado || porSubir == 0 ? null : () => _subir(lider),
                child: Text(_ocupado ? 'Subiendo…' : 'Subir ${contar(porSubir, 'archivo', 'archivos')}'),
              ),
              if (lider == null) const Text('Primero busca quién lo entrega.'),
            ],
          ),
        ],
      ],
    );
  }

  Widget _quienEntrega(BuildContext context, Lider lider) {
    final textos = Theme.of(context).textTheme;
    final padre = widget.estructura.encimaDe(lider).lastOrNull;
    final faltan = [if (lider.cedula == null) 'cédula', if (lider.celular == null) 'celular'];
    return Column(
      crossAxisAlignment: CrossAxisAlignment.start,
      children: [
        Text('Lo entrega', style: textos.bodySmall),
        Wrap(
          crossAxisAlignment: WrapCrossAlignment.center,
          spacing: 12,
          children: [
            Text(lider.nombre, style: textos.titleMedium),
            if ([?lider.codigo, if (padre != null) 'trabaja para ${padre.nombre}'] case final quien
                when quien.isNotEmpty)
              Text(quien.join(', '), style: textos.bodySmall),
            TextButton(onPressed: _ocupado ? null : () => widget.alElegirLider(null), child: const Text('Es otro')),
          ],
        ),
        if (faltan.isNotEmpty && Sesion.de(context).puede(Permiso.procesar))
          Wrap(
            crossAxisAlignment: WrapCrossAlignment.center,
            spacing: 8,
            children: [
              Text(
                'Falta su ${faltan.join(' y su ')}. Con eso es más fácil reconocerlo la próxima vez.',
                style: textos.bodySmall,
              ),
              TextButton(
                onPressed: _ocupado
                    ? null
                    : () async {
                        final guardo = await completarDatos(context, widget.api, widget.campanaId, lider);
                        if (guardo ?? false) widget.alCambiarLideres();
                      },
                child: const Text('Completar'),
              ),
            ],
          ),
      ],
    );
  }

  Widget _renglon(BuildContext context, _Pendiente pendiente) {
    final textos = Theme.of(context).textTheme;
    return Padding(
      padding: const EdgeInsets.only(top: 12),
      child: Row(
        children: [
          Expanded(
            child: Column(
              crossAxisAlignment: CrossAxisAlignment.start,
              children: [
                Text(pendiente.archivo.name, style: textos.titleSmall),
                Text(
                  pendiente.error ?? peso(pendiente.tamano),
                  style: pendiente.error == null
                      ? textos.bodySmall
                      : TextStyle(color: Theme.of(context).colorScheme.error),
                ),
              ],
            ),
          ),
          if (pendiente == _subiendo)
            const Padding(
              padding: EdgeInsets.all(14),
              child: SizedBox.square(
                dimension: 20,
                child: CircularProgressIndicator(strokeWidth: 2, semanticsLabel: 'Subiendo'),
              ),
            )
          else
            IconButton(
              tooltip: 'Quitar ${pendiente.archivo.name}',
              onPressed: _ocupado ? null : () => setState(() => _pendientes.remove(pendiente)),
              icon: const Icon(Icons.close),
            ),
        ],
      ),
    );
  }
}
