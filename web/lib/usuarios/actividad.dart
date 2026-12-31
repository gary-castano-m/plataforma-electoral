import 'package:material_ui/material_ui.dart';

import '../comun/estados.dart';
import '../comun/formatos.dart';
import '../datos/api.dart';
import '../datos/modelos.dart';

/// Lo último que hizo un usuario, lo más reciente primero.
Future<void> mostrarActividad(BuildContext context, Api api, Usuario usuario) => showDialog<void>(
  context: context,
  builder: (dialogo) => AlertDialog(
    title: Text('Lo que ha hecho ${usuario.nombre}'),
    content: SizedBox(
      width: 480,
      height: 420,
      child: _Actividad(api: api, usuario: usuario),
    ),
    actions: [TextButton(onPressed: () => Navigator.pop(dialogo), child: const Text('Cerrar'))],
  ),
);

class _Actividad extends StatefulWidget {
  const _Actividad({required this.api, required this.usuario});

  final Api api;
  final Usuario usuario;

  @override
  State<_Actividad> createState() => _ActividadState();
}

class _ActividadState extends State<_Actividad> {
  final _hechos = <Actividad>[];
  bool _hayMas = false;
  late Future<bool> _pedido = _pedir();

  Future<bool> _pedir() async {
    final nuevos = await widget.api.actividad(widget.usuario.id, pagina: _hechos.length ~/ Api.registrosPorPagina);
    _hechos.addAll(nuevos);
    _hayMas = nuevos.length == Api.registrosPorPagina;
    return true;
  }

  void _mas() => setState(() {
    _pedido = _pedir();
  });

  @override
  Widget build(BuildContext context) => Esperar(
    dato: _pedido,
    alReintentar: _mas,
    construir: (context, _) {
      if (_hechos.isEmpty) return const Text('Todavía nada.');
      final textos = Theme.of(context).textTheme;
      return ListView(
        children: [
          for (final hecho in _hechos)
            Padding(
              padding: const EdgeInsets.symmetric(vertical: 6),
              child: Column(
                crossAxisAlignment: CrossAxisAlignment.start,
                children: [
                  Text(hecho.accion),
                  Text([diaYHora(hecho.ocurrioEn), ?hecho.campana].join('. '), style: textos.bodySmall),
                ],
              ),
            ),
          if (_hayMas) TextButton(onPressed: _mas, child: const Text('Ver más')),
        ],
      );
    },
  );
}
