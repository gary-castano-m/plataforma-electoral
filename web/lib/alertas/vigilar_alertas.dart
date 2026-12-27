import 'dart:async';

import 'package:material_ui/material_ui.dart';

import '../datos/api.dart';
import '../datos/modelos.dart';

/// Pregunta por las alertas sin atender al abrir, cada minuto y cada vez que cambia [version], para que una nueva
/// salga sola aunque los registros los haya mandado otro programa.
class VigilarAlertas extends StatefulWidget {
  const VigilarAlertas({required this.api, required this.construir, this.version = 0, super.key});

  final Api api;
  final int version;

  /// `alertas` es `null` mientras no se sepa. `error` dice por qué falló la última consulta; las alertas que ya se
  /// conocían siguen a la vista.
  final Widget Function(List<Alerta>? alertas, String? error, VoidCallback consultar) construir;

  @override
  State<VigilarAlertas> createState() => _VigilarAlertasState();
}

class _VigilarAlertasState extends State<VigilarAlertas> {
  late final Timer _reloj;
  List<Alerta>? _alertas;
  String? _error;

  /// Para no quedarse con una respuesta vieja que llegue después de una nueva.
  int _consulta = 0;

  @override
  void initState() {
    super.initState();
    _reloj = Timer.periodic(const Duration(minutes: 1), (_) => _consultar());
    _consultar();
  }

  @override
  void didUpdateWidget(VigilarAlertas anterior) {
    super.didUpdateWidget(anterior);
    if (anterior.version != widget.version) _consultar();
  }

  @override
  void dispose() {
    _reloj.cancel();
    super.dispose();
  }

  Future<void> _consultar() async {
    final consulta = ++_consulta;
    List<Alerta>? alertas;
    String? error;
    try {
      alertas = await widget.api.alertas();
    } on ErrorDeApi catch (e) {
      error = e.mensaje;
    }
    if (!mounted || consulta != _consulta) return;
    setState(() {
      _alertas = alertas ?? _alertas;
      _error = error;
    });
  }

  @override
  Widget build(BuildContext context) => widget.construir(_alertas, _error, _consultar);
}
