import 'package:material_ui/material_ui.dart';

import '../comun/dialogo_de_guardar.dart';
import '../datos/api.dart';
import '../datos/modelos.dart';
import '../tema.dart';

/// Líderes de campañas distintas que podrían ser la misma persona. Es interna, como las alertas.
class PorAclarar extends StatefulWidget {
  const PorAclarar({required this.api, required this.alertas, required this.alResolver, super.key});

  final Api api;

  /// Las que ya se ven arriba: esas parejas se aclaran ahí. Cuando cambia, se pregunta otra vez.
  final List<Alerta> alertas;
  final VoidCallback alResolver;

  @override
  State<PorAclarar> createState() => _PorAclararState();
}

class _PorAclararState extends State<PorAclarar> {
  /// Con más, taparían la lista de campañas, que está debajo.
  static const _aLaVista = 2;

  bool _todas = false;
  List<PosibleMismo> _posibles = const [];
  String? _error;

  @override
  void initState() {
    super.initState();
    _consultar();
  }

  @override
  void didUpdateWidget(PorAclarar anterior) {
    super.didUpdateWidget(anterior);
    if (!identical(anterior.alertas, widget.alertas)) _consultar();
  }

  Future<void> _consultar() async {
    try {
      final posibles = await widget.api.porAclarar();
      if (mounted) {
        setState(() {
          _posibles = posibles;
          _error = null;
        });
      }
    } on ErrorDeApi catch (error) {
      if (mounted) setState(() => _error = error.mensaje);
    }
  }

  @override
  Widget build(BuildContext context) {
    final enAlertas = {
      for (final a in widget.alertas) ...[(a.una.liderId, a.otra.liderId), (a.otra.liderId, a.una.liderId)],
    };
    final posibles = _posibles.where((p) => !enAlertas.contains((p.unLiderId, p.otroLiderId))).toList();
    return Column(
      crossAxisAlignment: CrossAxisAlignment.stretch,
      spacing: 12,
      children: [
        if (_error case final error?) MensajeDeError('No se pudo revisar si hay líderes repetidos. $error'),
        if (posibles.isNotEmpty) Text('Líderes por aclarar', style: Theme.of(context).textTheme.titleMedium),
        for (final posible in _todas ? posibles : posibles.take(_aLaVista))
          DecoratedBox(
            key: ValueKey((posible.unLiderId, posible.otroLiderId)),
            decoration: BoxDecoration(
              color: Colores.papel,
              border: Border.all(color: Colores.linea),
              borderRadius: BorderRadius.circular(8),
            ),
            child: Padding(
              padding: const EdgeInsets.all(16),
              child: Column(
                crossAxisAlignment: CrossAxisAlignment.start,
                spacing: 12,
                children: [
                  Text(posible.pregunta),
                  BotonesParaAclarar(
                    api: widget.api,
                    unLiderId: posible.unLiderId,
                    otroLiderId: posible.otroLiderId,
                    alResolver: widget.alResolver,
                  ),
                ],
              ),
            ),
          ),
        if (!_todas && posibles.length > _aLaVista)
          Align(
            alignment: Alignment.centerLeft,
            child: TextButton(
              onPressed: () => setState(() => _todas = true),
              child: Text('Ver las ${posibles.length} preguntas'),
            ),
          ),
      ],
    );
  }
}

/// Responde si dos líderes son la misma persona.
class BotonesParaAclarar extends StatelessWidget {
  const BotonesParaAclarar({
    required this.api,
    required this.unLiderId,
    required this.otroLiderId,
    required this.alResolver,
    super.key,
  });

  final Api api;
  final String unLiderId;
  final String otroLiderId;
  final VoidCallback alResolver;

  Future<void> _responder(BuildContext context, {required bool esElMismo}) async {
    final mensajes = ScaffoldMessenger.of(context);
    var mensaje = 'Quedaron como dos personas distintas. No se vuelve a preguntar.';
    SnackBarAction? deshacer;
    try {
      if (esElMismo) {
        await api.unirLideres(unLiderId, otroLiderId);
        mensaje = 'Quedaron como la misma persona, con un solo código.';
        deshacer = SnackBarAction(label: 'Deshacer', onPressed: () => _separar(mensajes));
      } else {
        await api.distinguirLideres(unLiderId, otroLiderId);
      }
      alResolver();
    } on ErrorDeApi catch (error) {
      mensaje = error.mensaje;
    }
    mensajes
      ..hideCurrentSnackBar()
      ..showSnackBar(
        SnackBar(content: Text(mensaje), action: deshacer, persist: false, duration: const Duration(seconds: 10)),
      );
  }

  Future<void> _separar(ScaffoldMessengerState mensajes) async {
    var mensaje = 'Se separaron: son dos personas distintas.';
    try {
      await api.separarLider(otroLiderId);
      alResolver();
    } on ErrorDeApi catch (error) {
      mensaje = error.mensaje;
    }
    mensajes.showSnackBar(SnackBar(content: Text(mensaje)));
  }

  @override
  Widget build(BuildContext context) => Wrap(
    spacing: 8,
    runSpacing: 8,
    children: [
      OutlinedButton(
        onPressed: () => _responder(context, esElMismo: true),
        child: const Text('Sí, es la misma persona'),
      ),
      OutlinedButton(onPressed: () => _responder(context, esElMismo: false), child: const Text('No, son dos personas')),
    ],
  );
}
