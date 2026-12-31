import 'package:go_router/go_router.dart';
import 'package:material_ui/material_ui.dart';

import '../datos/api.dart';
import '../datos/modelos.dart';
import '../tema.dart';
import 'estados.dart';

/// Carga la campaña y su estructura, que es lo que necesitan todas sus pantallas.
class DatosCampana extends StatefulWidget {
  const DatosCampana({required this.api, required this.campanaId, required this.construir, super.key});

  final Api api;
  final String campanaId;

  /// `version` sube con cada carga; `actualizar` pide todo otra vez.
  final Widget Function(Campana campana, Estructura estructura, int version, VoidCallback actualizar) construir;

  @override
  State<DatosCampana> createState() => _DatosCampanaState();
}

class _DatosCampanaState extends State<DatosCampana> {
  int _version = 0;
  late Future<(Campana?, Estructura, int)> _datos = _pedir();

  Future<(Campana?, Estructura, int)> _pedir() async {
    final version = _version;
    final (campanas, estructura) = await (widget.api.campanas(), widget.api.estructura(widget.campanaId)).wait;
    return (campanas.where((c) => c.id == widget.campanaId).firstOrNull, estructura, version);
  }

  void _actualizar() => setState(() {
    _version++;
    // Si la sesión terminó, la pantalla se cierra antes de poder mostrar el error, y no es una falla.
    _datos = _pedir()..ignore();
  });

  @override
  Widget build(BuildContext context) => Material(
    child: Esperar(
      dato: _datos,
      alReintentar: _actualizar,
      construir: (context, datos) {
        final (campana, estructura, version) = datos;
        if (campana == null) {
          return Aviso(
            icono: Icons.search_off,
            titulo: 'Esta campaña no existe',
            detalle: 'Puede que el enlace sea viejo.',
            accion: FilledButton(onPressed: () => context.go('/'), child: const Text('Ver las campañas')),
          );
        }
        return Theme(
          data: temaClaro(ColorDeCampana.de(campana.color)),
          child: widget.construir(campana, estructura, version, _actualizar),
        );
      },
    ),
  );
}
