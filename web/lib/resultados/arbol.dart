import 'package:material_ui/material_ui.dart';

import '../comun/formatos.dart';
import '../datos/modelos.dart';
import '../tema.dart';
import 'reevaluar.dart';
import 'seleccion.dart';

/// La lista de la izquierda: grupos, líderes y sublíderes, cada uno debajo de quien lo trae.
/// A la derecha, su aprovechamiento real junto con su gente y, debajo, los dos números de donde sale.
class Arbol extends StatefulWidget {
  const Arbol({
    required this.estructura,
    required this.seleccion,
    required this.alElegir,
    this.porReevaluar = const [],
    super.key,
  });

  final Estructura estructura;

  /// `null` si no hay nada marcado, como en un celular donde la lista ocupa toda la pantalla.
  final Seleccion? seleccion;
  final ValueChanged<Seleccion> alElegir;

  /// Vacía si quien mira no debe saberlo.
  final List<PorReevaluar> porReevaluar;

  @override
  State<Arbol> createState() => _ArbolState();
}

class _ArbolState extends State<Arbol> {
  final _plegados = <String>{};

  @override
  void initState() {
    super.initState();
    // Los grupos empiezan abiertos y los líderes cerrados: con muchos sublíderes la lista sería eterna.
    _plegados.addAll(widget.estructura.porId.values.where((l) => l.tieneSublideres).map((l) => l.id));
    _abrirHastaElElegido();
  }

  @override
  void didUpdateWidget(Arbol anterior) {
    super.didUpdateWidget(anterior);
    if (anterior.seleccion != widget.seleccion) _abrirHastaElElegido();
  }

  void _abrirHastaElElegido() {
    final elegido = widget.estructura.porId[widget.seleccion?.liderId];
    if (elegido == null) return;
    final encima = widget.estructura.encimaDe(elegido);
    _plegados.removeAll(encima.map((l) => l.id));
    _plegados.remove((encima.firstOrNull ?? elegido).grupoId);
  }

  void _plegar(String id) => setState(() => _plegados.remove(id) || _plegados.add(id));

  @override
  Widget build(BuildContext context) {
    final estructura = widget.estructura;
    final renglones = <Widget>[
      _Renglon(
        nombre: 'Toda la campaña',
        totales: estructura.totales,
        resaltado: true,
        elegido: widget.seleccion?.esCampana ?? false,
        alTocar: () => widget.alElegir(const Seleccion.campana()),
      ),
      for (final grupo in estructura.grupos) ...[
        _Renglon(
          nombre: grupo.nombre,
          detalle: 'Grupo, ${contar(grupo.lideres.length, 'líder', 'líderes')}',
          totales: grupo.totales,
          resaltado: true,
          elegido: widget.seleccion?.grupoId == grupo.id,
          alTocar: () => widget.alElegir(Seleccion.grupo(grupo.id)),
          plegado: grupo.lideres.isEmpty ? null : _plegados.contains(grupo.id),
          alPlegar: () => _plegar(grupo.id),
        ),
        if (!_plegados.contains(grupo.id))
          for (final lider in grupo.lideres) ..._rama(lider, 1),
      ],
      if (estructura.grupos.isNotEmpty && estructura.lideresSinGrupo.isNotEmpty)
        Padding(
          padding: const EdgeInsets.fromLTRB(16, 20, 16, 6),
          child: Text('Sin grupo', style: Theme.of(context).textTheme.bodySmall),
        ),
      for (final lider in estructura.lideresSinGrupo) ..._rama(lider, 0),
    ];
    return ListView.builder(
      padding: const EdgeInsets.symmetric(vertical: 8),
      itemCount: renglones.length,
      itemBuilder: (_, i) => renglones[i],
    );
  }

  Iterable<Widget> _rama(Lider lider, int nivel) sync* {
    final debajo = lider.personasDebajo;
    yield _Renglon(
      nombre: lider.nombre,
      detalle: debajo == 0 ? null : contar(debajo, 'sublíder', 'sublíderes'),
      totales: lider.conSublideres,
      nivel: nivel,
      elegido: widget.seleccion?.liderId == lider.id,
      alTocar: () => widget.alElegir(Seleccion.lider(lider.id)),
      plegado: lider.tieneSublideres ? _plegados.contains(lider.id) : null,
      alPlegar: () => _plegar(lider.id),
      porReevaluar: widget.porReevaluar.any((p) => p.liderId == lider.id),
    );
    if (_plegados.contains(lider.id)) return;
    for (final sublider in lider.sublideres) {
      yield* _rama(sublider, nivel + 1);
    }
  }
}

class _Renglon extends StatelessWidget {
  const _Renglon({
    required this.nombre,
    required this.totales,
    required this.elegido,
    required this.alTocar,
    this.detalle,
    this.nivel = 0,
    this.resaltado = false,
    this.plegado,
    this.alPlegar,
    this.porReevaluar = false,
  });

  final String nombre;
  final String? detalle;
  final Totales totales;
  final int nivel;
  final bool resaltado;
  final bool elegido;
  final VoidCallback alTocar;

  /// `null` si no tiene a nadie debajo.
  final bool? plegado;
  final VoidCallback? alPlegar;
  final bool porReevaluar;

  @override
  Widget build(BuildContext context) {
    final textos = Theme.of(context).textTheme;
    return Semantics(
      selected: elegido,
      child: InkWell(
        onTap: alTocar,
        child: Container(
          constraints: const BoxConstraints(minHeight: 44),
          color: elegido ? Colores.acentoSuave : null,
          // Después de varios niveles se deja de correr a la derecha, para que el nombre siempre quepa.
          padding: EdgeInsets.only(left: 4 + 16.0 * nivel.clamp(0, 6), right: 16, top: 4, bottom: 4),
          child: Row(
            children: [
              SizedBox(
                width: 36,
                child: plegado == null
                    ? null
                    : IconButton(
                        visualDensity: VisualDensity.compact,
                        tooltip: plegado! ? 'Mostrar la gente de $nombre' : 'Ocultar la gente de $nombre',
                        onPressed: alPlegar,
                        icon: Icon(plegado! ? Icons.chevron_right : Icons.expand_more, size: 20),
                      ),
              ),
              Expanded(
                child: Column(
                  crossAxisAlignment: CrossAxisAlignment.start,
                  children: [
                    Text(nombre, style: resaltado ? textos.titleSmall : textos.bodyMedium),
                    if (detalle != null) Text(detalle!, style: textos.bodySmall),
                    if (totales.faltan > 0)
                      Text(
                        '${totales.faltan == 1 ? 'Falta' : 'Faltan'} ${cifra(totales.faltan)} por comprobar',
                        style: textos.bodySmall,
                      ),
                    if (porReevaluar) const EtiquetaPorReevaluar(),
                  ],
                ),
              ),
              const SizedBox(width: 8),
              Column(
                crossAxisAlignment: CrossAxisAlignment.end,
                children: [
                  if (totales.aprovechamiento case final parte?)
                    Text(
                      porcentaje(parte),
                      semanticsLabel:
                          'aprovechamiento real${totales.esParcial ? ' por ahora' : ''} ${porcentaje(parte)}',
                      style: textos.titleSmall?.copyWith(fontFeatures: cifrasAlineadas),
                    ),
                  if (totales.entregados > 0)
                    Text(
                      '${cifra(totales.sirven)} de ${cifra(totales.entregados)}',
                      semanticsLabel: 'sirven ${cifra(totales.sirven)} de ${cifra(totales.entregados)} entregados',
                      style: textos.bodySmall?.copyWith(fontFeatures: cifrasAlineadas),
                    ),
                ],
              ),
            ],
          ),
        ),
      ),
    );
  }
}
