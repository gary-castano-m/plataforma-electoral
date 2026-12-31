import 'package:material_ui/material_ui.dart';

import '../comun/formatos.dart';
import '../datos/api.dart';
import '../datos/modelos.dart';
import '../presentacion/presentacion.dart';
import '../sesion/sesion.dart';
import '../tema.dart';

/// Pregunta quiénes tienen muchas fallas, si quien mira puede saberlo. Es una opinión sobre una persona: no la ven el
/// candidato ni sus asistentes, y mientras se presenta la pantalla ni siquiera se pide.
class BuscarPorReevaluar extends StatefulWidget {
  const BuscarPorReevaluar({required this.api, required this.campanaId, required this.construir, super.key});

  final Api api;
  final String campanaId;
  final Widget Function(List<PorReevaluar> porReevaluar) construir;

  @override
  State<BuscarPorReevaluar> createState() => _BuscarPorReevaluarState();
}

class _BuscarPorReevaluarState extends State<BuscarPorReevaluar> {
  Future<List<PorReevaluar>>? _pedidos;

  @override
  void didChangeDependencies() {
    super.didChangeDependencies();
    final puede = Sesion.de(context).puede(Permiso.procesar) && Presentacion.de(context).campanaId == null;
    // Si falla, la calidad de cada líder sigue a la vista: solo falta la etiqueta, y vuelve al actualizar.
    _pedidos = puede
        ? _pedidos ?? widget.api.porReevaluar(widget.campanaId).onError<ErrorDeApi>((_, _) => const [])
        : null;
  }

  @override
  Widget build(BuildContext context) => FutureBuilder(
    future: _pedidos,
    builder: (_, foto) => widget.construir(_pedidos == null ? const [] : foto.data ?? const []),
  );
}

class EtiquetaPorReevaluar extends StatelessWidget {
  const EtiquetaPorReevaluar({super.key});

  @override
  Widget build(BuildContext context) => const Row(
    mainAxisSize: MainAxisSize.min,
    spacing: 4,
    children: [
      Icon(Icons.rule, size: 16, color: Colores.tinta),
      Flexible(
        child: Text('Por reevaluar', style: TextStyle(fontSize: 13, height: 1.4, fontWeight: FontWeight.w600)),
      ),
    ],
  );
}

/// Quiénes, y por qué. Con varios, el motivo de cada uno sale al abrirlo.
class AvisoPorReevaluar extends StatelessWidget {
  const AvisoPorReevaluar(this.lideres, {required this.elegido, required this.alElegir, super.key});

  final List<PorReevaluar> lideres;

  /// El que se está mirando, si es uno.
  final String? elegido;
  final ValueChanged<String> alElegir;

  @override
  Widget build(BuildContext context) {
    final textos = Theme.of(context).textTheme;
    final propio = lideres.where((l) => l.liderId == elegido).firstOrNull;
    final otros = [
      for (final l in lideres)
        if (l != propio) l,
    ];
    return DecoratedBox(
      decoration: BoxDecoration(
        color: Colores.papel,
        border: Border.all(color: Colores.linea),
        borderRadius: BorderRadius.circular(8),
      ),
      child: Padding(
        padding: const EdgeInsets.all(16),
        child: Column(
          crossAxisAlignment: CrossAxisAlignment.start,
          spacing: 6,
          children: [
            const EtiquetaPorReevaluar(),
            if (propio != null) ...[
              Text(propio.motivo),
              Text('Se mide solo lo que entregó directamente.', style: textos.bodySmall),
            ],
            if (otros.isNotEmpty) ...[
              if (propio != null) Text('También, de su gente:', style: textos.bodySmall),
              Wrap(
                spacing: 8,
                children: [
                  for (final lider in otros)
                    TextButton(
                      onPressed: () => alElegir(lider.liderId),
                      child: Text('${lider.nombre}, calidad ${porcentaje(lider.calidad)}'),
                    ),
                ],
              ),
            ],
            Text('El candidato y sus asistentes no ven este aviso.', style: textos.bodySmall),
          ],
        ),
      ),
    );
  }
}
