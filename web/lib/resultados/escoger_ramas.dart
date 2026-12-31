import 'package:material_ui/material_ui.dart';
import 'package:url_launcher/url_launcher.dart';

import '../comun/formatos.dart';
import '../comun/situaciones.dart';
import '../datos/api.dart';
import '../datos/modelos.dart';
import '../tema.dart';
import 'seleccion.dart';

/// Pregunta qué ramas salen en el detallado, y abre el PDF en otra pestaña.
Future<void> escogerRamas(
  BuildContext context, {
  required Api api,
  required Campana campana,
  required Estructura estructura,
  required Seleccion seleccion,
}) => showDialog<void>(
  context: context,
  builder: (_) => _EscogerRamas(
    raiz: _Rama.de(campana, estructura, seleccion),
    direccion: (ramas, forma) => api.detallado(
      campana.id,
      liderId: seleccion.liderId,
      grupoId: seleccion.grupoId,
      con: ramas.con,
      sin: ramas.sin,
      todosUnoPorUno: forma.todosUnoPorUno,
      situacion: forma.situacion,
    ),
  ),
);

/// La campaña, un grupo, un líder o un sublíder, con los que tiene debajo.
class _Rama {
  _Rama({required this.id, required this.nombre, required this.hijas, this.propio = const Totales()});

  factory _Rama.de(Campana campana, Estructura estructura, Seleccion seleccion) {
    if (estructura.porId[seleccion.liderId] case final lider?) return _Rama._deLider(lider);
    if (estructura.grupo(seleccion.grupoId ?? '') case final grupo?) return _Rama._deGrupo(grupo);
    return _Rama(
      id: campana.id,
      nombre: 'Toda la campaña',
      hijas: [...estructura.grupos.map(_Rama._deGrupo), ...estructura.lideresSinGrupo.map(_Rama._deLider)],
    );
  }

  factory _Rama._deGrupo(Grupo grupo) =>
      _Rama(id: grupo.id, nombre: grupo.nombre, hijas: grupo.lideres.map(_Rama._deLider).toList());

  factory _Rama._deLider(Lider lider) => _Rama(
    id: lider.id,
    nombre: lider.nombre,
    propio: lider.propio,
    hijas: lider.sublideres.map(_Rama._deLider).toList(),
  );

  final String id;
  final String nombre;
  final List<_Rama> hijas;

  /// Lo que entregó directamente. En la campaña y en un grupo, nada: entregan sus líderes.
  final Totales propio;

  Iterable<_Rama> get todas => [this, for (final hija in hijas) ...hija.todas];
}

/// Cómo salen los registros de las ramas marcadas.
class _Forma {
  const _Forma(this.nombre, {this.todosUnoPorUno = false, this.situacion});

  static final opciones = [
    const _Forma('Los que no cuentan'),
    const _Forma('Todos', todosUnoPorUno: true),
    for (final situacion in Situacion.values)
      if (situacion != Situacion.desconocida)
        _Forma('Solo: ${Apariencia.de(situacion).nombre.toLowerCase()}', situacion: situacion),
  ];

  final String nombre;
  final bool todosUnoPorUno;
  final Situacion? situacion;

  int unoPorUno(Totales t) => switch (situacion) {
    null => todosUnoPorUno ? t.entregados : t.entregados - t.cuentan,
    final una => t.de(una),
  };

  int porPuesto(Totales t) => situacion == null && !todosUnoPorUno ? t.cuentan : 0;
}

class _EscogerRamas extends StatefulWidget {
  const _EscogerRamas({required this.raiz, required this.direccion});

  final _Rama raiz;
  final Uri Function(({List<String> con, List<String> sin}) ramas, _Forma forma) direccion;

  @override
  State<_EscogerRamas> createState() => _EscogerRamasState();
}

class _EscogerRamasState extends State<_EscogerRamas> {
  /// Solo donde se dijo algo distinto de lo que se dijo más arriba: así la dirección queda corta.
  final _dicho = <String, bool>{};
  late final _abiertas = <String>{widget.raiz.id};
  _Forma _forma = _Forma.opciones.first;

  void _marcar(_Rama rama, bool heredado, bool valor) => setState(() {
    for (final una in rama.todas) {
      _dicho.remove(una.id);
    }
    if (valor != heredado) _dicho[rama.id] = valor;
  });

  /// Las personas marcadas, cada una con lo que entregó directamente.
  Iterable<_Rama> _marcadas(_Rama rama, bool heredado) sync* {
    final marcada = _dicho[rama.id] ?? heredado;
    if (marcada) yield rama;
    for (final hija in rama.hijas) {
      yield* _marcadas(hija, marcada);
    }
  }

  @override
  Widget build(BuildContext context) {
    final textos = Theme.of(context).textTheme;
    final personas = _marcadas(widget.raiz, false)
        .map((r) => (unoPorUno: _forma.unoPorUno(r.propio), porPuesto: _forma.porPuesto(r.propio)))
        .where((p) => p.unoPorUno + p.porPuesto > 0)
        .toList();
    final unoPorUno = personas.fold(0, (suma, p) => suma + p.unoPorUno);
    final porPuesto = personas.fold(0, (suma, p) => suma + p.porPuesto);
    return AlertDialog(
      title: const Text('Detallado con filtros'),
      content: SizedBox(
        width: 560,
        height: MediaQuery.sizeOf(context).height * .7,
        child: Column(
          crossAxisAlignment: CrossAxisAlignment.stretch,
          children: [
            Expanded(
              child: ListView(
                children: [
                  Text(
                    'Marca a quienes quieres ver en detalle. Los demás salen en una línea de resumen, '
                    'y los totales no cambian.',
                    style: textos.bodyMedium,
                  ),
                  const SizedBox(height: 16),
                  DropdownButtonFormField<_Forma>(
                    initialValue: _forma,
                    isExpanded: true,
                    decoration: const InputDecoration(labelText: 'Qué va uno por uno'),
                    items: [
                      for (final opcion in _Forma.opciones)
                        DropdownMenuItem(
                          value: opcion,
                          child: Text(opcion.nombre, overflow: TextOverflow.ellipsis),
                        ),
                    ],
                    onChanged: (elegido) => setState(() => _forma = elegido!),
                  ),
                  const SizedBox(height: 8),
                  ..._renglones(widget.raiz, 0, false),
                ],
              ),
            ),
            const SizedBox(height: 12),
            Semantics(
              liveRegion: true,
              child: Text(
                personas.isEmpty
                    ? 'Todavía no sale nadie en detalle.'
                    : 'De ${contar(personas.length, 'persona', 'personas')}: '
                          '${contar(unoPorUno, 'registro', 'registros')} uno por uno'
                          '${porPuesto == 0 ? '' : ' y ${cifra(porPuesto)} por puesto'}.',
                style: textos.titleSmall,
              ),
            ),
            Text('Lleva nombres y cédulas: es de uso interno.', style: textos.bodySmall),
          ],
        ),
      ),
      actions: [
        TextButton(onPressed: () => Navigator.pop(context), child: const Text('Cancelar')),
        FilledButton(
          onPressed: personas.isEmpty
              ? null
              : () {
                  final ramas = (
                    con: [
                      for (final MapEntry(:key, :value) in _dicho.entries)
                        if (value) key,
                    ],
                    sin: [
                      for (final MapEntry(:key, :value) in _dicho.entries)
                        if (!value) key,
                    ],
                  );
                  launchUrl(widget.direccion(ramas, _forma), webOnlyWindowName: '_blank');
                  Navigator.pop(context);
                },
          child: const Text('Abrir el PDF'),
        ),
      ],
    );
  }

  Iterable<Widget> _renglones(_Rama rama, int nivel, bool heredado) sync* {
    final marcada = _dicho[rama.id] ?? heredado;
    final abierta = _abiertas.contains(rama.id);
    // A medias si a alguien de adentro se le dijo otra cosa.
    final aMedias = rama.todas.skip(1).any((r) => (_dicho[r.id] ?? marcada) != marcada);
    final cuantos = rama.todas.fold(0, (suma, r) => suma + _forma.unoPorUno(r.propio) + _forma.porPuesto(r.propio));
    yield Padding(
      padding: EdgeInsets.only(left: 16.0 * nivel.clamp(0, 5)),
      child: Row(
        children: [
          SizedBox(
            width: 36,
            child: rama.hijas.isEmpty
                ? null
                : IconButton(
                    visualDensity: VisualDensity.compact,
                    tooltip: abierta ? 'Ocultar la gente de ${rama.nombre}' : 'Mostrar la gente de ${rama.nombre}',
                    onPressed: () => setState(() => _abiertas.remove(rama.id) || _abiertas.add(rama.id)),
                    icon: Icon(abierta ? Icons.expand_more : Icons.chevron_right, size: 20),
                  ),
          ),
          Expanded(
            child: CheckboxListTile(
              dense: true,
              contentPadding: const EdgeInsets.only(right: 8),
              controlAffinity: ListTileControlAffinity.leading,
              tristate: true,
              value: aMedias ? null : marcada,
              title: Text(rama.nombre),
              secondary: Text(
                cifra(cuantos),
                semanticsLabel: contar(cuantos, 'registro', 'registros'),
                style: Theme.of(context).textTheme.bodyMedium?.copyWith(fontFeatures: cifrasAlineadas),
              ),
              // A medias se completa; completa se quita.
              onChanged: (_) => _marcar(rama, heredado, aMedias || !marcada),
            ),
          ),
        ],
      ),
    );
    if (!abierta) return;
    for (final hija in rama.hijas) {
      yield* _renglones(hija, nivel + 1, marcada);
    }
  }
}
