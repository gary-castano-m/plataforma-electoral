import 'package:desktop_drop/desktop_drop.dart';
import 'package:file_selector/file_selector.dart';
import 'package:material_ui/material_ui.dart';

import '../comun/formatos.dart';
import '../datos/api.dart';
import '../datos/modelos.dart';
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
    required this.alSubir,
    super.key,
  });

  final Api api;
  final String campanaId;
  final Estructura estructura;

  /// `null` si todavía no se ha elegido.
  final Lider? lider;
  final ValueChanged<Lider> alElegirLider;
  final VoidCallback alSubir;

  @override
  State<FormularioCarga> createState() => _FormularioCargaState();
}

class _FormularioCargaState extends State<FormularioCarga> {
  // El backend rechaza lo que pase de aquí. Se comprueba antes para no hacer esperar un envío que va a fallar.
  static const _tamanoMaximo = 30 * 1024 * 1024;

  final _pendientes = <_Pendiente>[];
  DateTime _entregadoEl = DateUtils.dateOnly(DateTime.now());
  bool _encima = false;
  _Pendiente? _subiendo;

  bool get _ocupado => _subiendo != null;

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
    final lideres = widget.estructura.porId.values;
    return Column(
      crossAxisAlignment: CrossAxisAlignment.start,
      children: [
        Wrap(
          spacing: 16,
          runSpacing: 16,
          children: [
            DropdownMenu<Lider>(
              key: ValueKey(lider?.id),
              width: 320,
              label: const Text('De quién son'),
              enabled: !_ocupado,
              initialSelection: lider,
              enableFilter: true,
              requestFocusOnTap: true,
              menuHeight: 420,
              dropdownMenuEntries: [
                for (final l in lideres)
                  DropdownMenuEntry(
                    value: l,
                    label: l.nombre,
                    // Puede haber dos personas con el mismo nombre: se distinguen por quién las trae.
                    trailingIcon: switch (widget.estructura.encimaDe(l).lastOrNull) {
                      final padre? => Text('de ${padre.nombre}', style: textos.bodySmall),
                      null => null,
                    },
                  ),
              ],
              onSelected: (elegido) {
                if (elegido != null) widget.alElegirLider(elegido);
              },
            ),
            SizedBox(
              // La misma altura del campo de al lado, que en computador es más bajo que en celular.
              height: 56 + Theme.of(context).visualDensity.baseSizeAdjustment.dy,
              child: OutlinedButton.icon(
                onPressed: _ocupado ? null : _elegirFecha,
                icon: const Icon(Icons.event_outlined, size: 20),
                label: Text('Los entregó el ${dia(_entregadoEl)}'),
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
              border: Border.all(color: _encima ? Colores.acento : Colores.linea, width: _encima ? 2 : 1),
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
              if (lider == null) const Text('Primero elige de quién son.'),
            ],
          ),
        ],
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
