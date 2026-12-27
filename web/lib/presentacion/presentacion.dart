import 'package:material_ui/material_ui.dart';

import 'memoria_de_pruebas.dart' if (dart.library.js_interop) 'memoria_web.dart';

/// El modo para mostrarle la pantalla a un candidato. Mientras dura solo se puede ver su campaña, y nada deja saber
/// que hay otras ni que hay alertas. Evita un descuido; no reemplaza a tener usuarios con contraseña.
class Presentacion extends ValueNotifier<String?> {
  Presentacion() : super(leer());

  /// La campaña que se está mostrando, o `null` si no se está presentando.
  String? get campanaId => value;

  void empezar(String campanaId) => _cambiar(campanaId);

  void terminar() => _cambiar(null);

  void _cambiar(String? campanaId) {
    guardar(campanaId);
    value = campanaId;
  }

  /// A dónde llevar a quien pida [ruta]: durante la presentación no se sale de la campaña, ni con el botón de atrás.
  String? desviar(Uri ruta) => switch (campanaId) {
    final id? when !ruta.path.startsWith('/campanas/$id/') => '/campanas/$id/resultados',
    _ => null,
  };

  static Presentacion de(BuildContext context) =>
      context.dependOnInheritedWidgetOfExactType<ConPresentacion>()!.notifier!;
}

class ConPresentacion extends InheritedNotifier<Presentacion> {
  const ConPresentacion({required Presentacion presentacion, required super.child, super.key})
    : super(notifier: presentacion);
}

/// Empieza o termina la presentación de una campaña.
class BotonDePresentacion extends StatelessWidget {
  const BotonDePresentacion({required this.campanaId, super.key});

  final String campanaId;

  @override
  Widget build(BuildContext context) {
    final presentacion = Presentacion.de(context);
    final presentando = presentacion.campanaId != null;
    return IconButton(
      tooltip: presentando ? 'Terminar la presentación' : 'Presentar',
      onPressed: () => presentando ? _terminar(context, presentacion) : _empezar(context, presentacion),
      icon: Icon(presentando ? Icons.cancel_presentation_outlined : Icons.present_to_all_outlined),
    );
  }

  Future<void> _empezar(BuildContext context, Presentacion presentacion) async {
    final si = await _preguntar(
      context,
      titulo: '¿Presentarle esta campaña al candidato?',
      detalle:
          'Se esconden las alertas, las demás campañas y los botones para cambiar la estructura. Sigue así aunque '
          'recargues la página, hasta que la termines o cierres la pestaña.',
      accion: 'Presentar',
    );
    if (si) presentacion.empezar(campanaId);
  }

  Future<void> _terminar(BuildContext context, Presentacion presentacion) async {
    // El candidato puede estar mirando también esta pregunta, así que no nombra lo que está escondido.
    final si = await _preguntar(
      context,
      titulo: '¿Terminar la presentación?',
      detalle: 'La pantalla vuelve a la vista de trabajo.',
      accion: 'Terminar',
    );
    if (si) presentacion.terminar();
  }

  static Future<bool> _preguntar(
    BuildContext context, {
    required String titulo,
    required String detalle,
    required String accion,
  }) async =>
      await showDialog<bool>(
        context: context,
        builder: (dialogo) => AlertDialog(
          title: Text(titulo),
          content: SizedBox(width: 420, child: Text(detalle)),
          actions: [
            TextButton(onPressed: () => Navigator.pop(dialogo), child: const Text('Cancelar')),
            FilledButton(onPressed: () => Navigator.pop(dialogo, true), child: Text(accion)),
          ],
        ),
      ) ??
      false;
}
