import 'package:material_ui/material_ui.dart';

/// Lo que se ve mientras algo carga, si falla o si no hay nada.
class Cargando extends StatelessWidget {
  const Cargando({super.key});

  @override
  Widget build(BuildContext context) => const Center(
    child: Padding(
      padding: EdgeInsets.all(48),
      child: CircularProgressIndicator(semanticsLabel: 'Cargando'),
    ),
  );
}

class Aviso extends StatelessWidget {
  const Aviso({required this.icono, required this.titulo, required this.detalle, this.accion, super.key});

  Aviso.error(Object error, {required VoidCallback alReintentar, super.key})
    : icono = Icons.cloud_off_outlined,
      titulo = 'No se pudo cargar',
      detalle = '$error',
      accion = FilledButton(onPressed: alReintentar, child: const Text('Intentar otra vez'));

  final IconData icono;
  final String titulo;
  final String detalle;
  final Widget? accion;

  @override
  Widget build(BuildContext context) {
    final textos = Theme.of(context).textTheme;
    return Center(
      child: Padding(
        padding: const EdgeInsets.all(32),
        child: ConstrainedBox(
          constraints: const BoxConstraints(maxWidth: 420),
          child: Column(
            mainAxisSize: MainAxisSize.min,
            children: [
              Icon(icono, size: 36, color: Theme.of(context).colorScheme.outline),
              const SizedBox(height: 12),
              Text(titulo, style: textos.titleMedium, textAlign: TextAlign.center),
              const SizedBox(height: 4),
              Text(detalle, style: textos.bodySmall, textAlign: TextAlign.center),
              if (accion != null) Padding(padding: const EdgeInsets.only(top: 20), child: accion),
            ],
          ),
        ),
      ),
    );
  }
}

/// Espera un dato y muestra lo que corresponda. Mientras llega uno nuevo deja a la vista el anterior, para
/// que la pantalla no parpadee.
class Esperar<T> extends StatelessWidget {
  const Esperar({required this.dato, required this.alReintentar, required this.construir, super.key});

  final Future<T> dato;
  final VoidCallback alReintentar;
  final Widget Function(BuildContext context, T dato) construir;

  @override
  Widget build(BuildContext context) => FutureBuilder(
    future: dato,
    builder: (context, foto) {
      if (foto.hasError && foto.connectionState == ConnectionState.done) {
        return Aviso.error(foto.error!, alReintentar: alReintentar);
      }
      final valor = foto.data;
      if (valor == null) return const Cargando();
      final esperando = foto.connectionState != ConnectionState.done;
      return AnimatedOpacity(
        opacity: esperando ? .5 : 1,
        duration: const Duration(milliseconds: 150),
        child: IgnorePointer(ignoring: esperando, child: construir(context, valor)),
      );
    },
  );
}
