import 'package:material_ui/material_ui.dart';

import '../comun/formatos.dart';
import '../datos/modelos.dart';
import '../tema.dart';

/// Dos preguntas que un solo porcentaje mezclaría: si los registros están bien (el líder) y cuántos votan donde esta
/// campaña los necesita (la campaña). Debajo, dónde vota la gente, que además sirve para filtrar el listado.
class PanelMedicion extends StatelessWidget {
  const PanelMedicion({
    required this.medicion,
    required this.alReintentar,
    required this.elegida,
    required this.alElegir,
    super.key,
  });

  static const _ultimas = 8;

  final Future<Medicion> medicion;
  final VoidCallback alReintentar;

  /// La que se está filtrando en el listado.
  final Zona? elegida;
  final ValueChanged<Zona> alElegir;

  @override
  Widget build(BuildContext context) => FutureBuilder(
    future: medicion,
    builder: (context, foto) {
      final textos = Theme.of(context).textTheme;
      if (foto.connectionState != ConnectionState.done) {
        return Text('Midiendo la calidad…', style: textos.bodySmall);
      }
      final medido = foto.data;
      if (medido == null) {
        return Wrap(
          crossAxisAlignment: WrapCrossAlignment.center,
          spacing: 8,
          children: [
            Text('No se pudo medir la calidad.', style: textos.bodySmall),
            TextButton(onPressed: alReintentar, child: const Text('Medir otra vez')),
          ],
        );
      }
      final medidas = medido.entregas.where((e) => e.calidad.porcentaje != null).toList();
      // Lo que importa es si viene mejorando: en una campaña larga, las primeras ya no lo dicen.
      final entregas = medidas.skip(medidas.length > _ultimas ? medidas.length - _ultimas : 0).toList();
      return Column(
        crossAxisAlignment: CrossAxisAlignment.stretch,
        children: [
          LayoutBuilder(
            builder: (context, medidas) {
              final cifras = [
                _Cifra(
                  nombre: medido.estimada ? 'Calidad (estimada)' : 'Calidad',
                  pregunta: '¿Los registros están bien, voten donde voten?',
                  medida: medido.calidad,
                  nota: medido.repetidosConOtros == 0
                      ? null
                      : '${contar(medido.repetidosConOtros, 'también lo trajo', 'también los trajo')} otro líder. '
                            'Eso no baja la calidad.',
                ),
                _Cifra(
                  nombre: 'Aprovechamiento',
                  pregunta: '¿Cuántos de los que están bien le sirven a esta campaña?',
                  medida: medido.aprovechamiento,
                ),
              ];
              return medidas.maxWidth < 560
                  ? Column(crossAxisAlignment: CrossAxisAlignment.stretch, spacing: 20, children: cifras)
                  : Row(
                      crossAxisAlignment: CrossAxisAlignment.start,
                      spacing: 32,
                      children: [for (final cifra in cifras) Expanded(child: cifra)],
                    );
            },
          ),
          if (entregas.length > 1) ...[
            const SizedBox(height: 20),
            Text(
              medidas.length > _ultimas ? 'Calidad de las últimas entregas' : 'Calidad de cada entrega',
              style: textos.titleSmall,
            ),
            const SizedBox(height: 4),
            Wrap(
              spacing: 24,
              runSpacing: 4,
              children: [
                for (final entrega in entregas)
                  Tooltip(
                    message: entrega.calidad.explicacion,
                    child: Text('${dia(entrega.entregadoEl)}: ${porcentaje(entrega.calidad.porcentaje!)}'),
                  ),
              ],
            ),
          ],
          if (medido.puestos.isNotEmpty) ...[
            const SizedBox(height: 24),
            Text('Dónde vota su gente', style: textos.titleMedium),
            Text('Toca un lugar para ver sus registros en el listado.', style: textos.bodySmall),
            const SizedBox(height: 8),
            _Lugares(puestos: medido.puestos, elegida: elegida, alElegir: alElegir),
          ],
        ],
      );
    },
  );
}

class _Cifra extends StatelessWidget {
  const _Cifra({required this.nombre, required this.pregunta, required this.medida, this.nota});

  final String nombre;
  final String pregunta;
  final Medida medida;
  final String? nota;

  @override
  Widget build(BuildContext context) {
    final textos = Theme.of(context).textTheme;
    return MergeSemantics(
      child: Column(
        crossAxisAlignment: CrossAxisAlignment.start,
        children: [
          Text(nombre, style: textos.titleMedium),
          Text(pregunta, style: textos.bodySmall),
          const SizedBox(height: 4),
          Text(
            medida.porcentaje == null ? 'Aún no se sabe' : porcentaje(medida.porcentaje!),
            style: medida.porcentaje == null ? textos.titleLarge : textos.headlineMedium,
          ),
          const SizedBox(height: 4),
          Text(medida.explicacion, style: textos.bodySmall),
          if (nota != null) Text(nota!, style: textos.bodySmall),
        ],
      ),
    );
  }
}

/// Un municipio, una localidad o un puesto, con lo que tiene adentro.
class _Lugar {
  _Lugar(this.nombre, this.zona, this.puestos, {this.dentro = const [], this.nota});

  final String nombre;
  final Zona zona;
  final List<VotosEnPuesto> puestos;
  final List<_Lugar> dentro;
  final String? nota;

  int get personas => puestos.fold(0, (suma, p) => suma + p.personas);
  int get cuentan => puestos.fold(0, (suma, p) => suma + p.cuentan);
}

/// Los municipios, y dentro de cada uno sus localidades y sus puestos. Son cantidades y no porcentajes: de un registro
/// fuera del censo no se sabe el lugar, y un porcentaje por zona escondería esas fallas.
class _Lugares extends StatefulWidget {
  const _Lugares({required this.puestos, required this.elegida, required this.alElegir});

  final List<VotosEnPuesto> puestos;
  final Zona? elegida;
  final ValueChanged<Zona> alElegir;

  @override
  State<_Lugares> createState() => _LugaresState();
}

class _LugaresState extends State<_Lugares> {
  late final List<_Lugar> _municipios = _agrupar(widget.puestos);
  late final Set<Zona> _abiertos = {
    // Con uno solo no hay nada que comparar: se muestra abierto.
    if (_municipios.length == 1) _municipios.single.zona,
    if (widget.elegida case final elegida?) ...[
      Zona(departamento: elegida.departamento, municipio: elegida.municipio),
      Zona(
        departamento: elegida.departamento,
        municipio: elegida.municipio,
        localidad: elegida.localidad,
        sinLocalidad: elegida.sinLocalidad,
      ),
    ],
  };
  bool _todos = false;

  static const _aLaVista = 8;

  static List<_Lugar> _agrupar(List<VotosEnPuesto> puestos) => [
    for (final MapEntry(key: (departamento, municipio), value: suyos) in _porClave(
      puestos,
      (p) => (p.departamento, p.municipio),
    ).entries)
      _municipio(departamento, municipio, suyos),
  ]..sort(_masGentePrimero);

  static _Lugar _municipio(String departamento, String municipio, List<VotosEnPuesto> puestos) {
    final zona = Zona(departamento: departamento, municipio: municipio);
    final porLocalidad = _porClave(puestos, (p) => p.localidad);
    return _Lugar(
      '$municipio ($departamento)',
      zona,
      puestos,
      dentro: porLocalidad.length == 1 && porLocalidad.keys.single == null
          ? _losPuestos(zona, puestos)
          : ([
              for (final MapEntry(key: localidad, value: suyos) in porLocalidad.entries)
                _localidad(departamento, municipio, localidad, suyos),
            ]..sort(_masGentePrimero)),
    );
  }

  static _Lugar _localidad(String departamento, String municipio, String? localidad, List<VotosEnPuesto> puestos) {
    final zona = Zona(
      departamento: departamento,
      municipio: municipio,
      localidad: localidad,
      sinLocalidad: localidad == null,
    );
    final sinConfirmar = puestos.where((p) => p.segunLaLista).length;
    return _Lugar(
      localidad ?? 'Localidad sin decir',
      zona,
      puestos,
      dentro: _losPuestos(zona, puestos),
      nota: sinConfirmar == 0
          ? null
          : '${contar(sinConfirmar, 'puesto sale', 'puestos salen')} de la lista de puestos, sin confirmar',
    );
  }

  static List<_Lugar> _losPuestos(Zona zona, List<VotosEnPuesto> puestos) => [
    for (final p in puestos)
      _Lugar(
        p.puesto,
        Zona(
          departamento: zona.departamento,
          municipio: zona.municipio,
          localidad: zona.localidad,
          sinLocalidad: zona.sinLocalidad,
          puesto: p.puesto,
        ),
        [p],
      ),
  ]..sort(_masGentePrimero);

  static Map<K, List<VotosEnPuesto>> _porClave<K>(List<VotosEnPuesto> puestos, K Function(VotosEnPuesto) clave) {
    final grupos = <K, List<VotosEnPuesto>>{};
    for (final puesto in puestos) {
      grupos.putIfAbsent(clave(puesto), () => []).add(puesto);
    }
    return grupos;
  }

  static int _masGentePrimero(_Lugar a, _Lugar b) => b.personas.compareTo(a.personas);

  @override
  Widget build(BuildContext context) {
    final estilo = Theme.of(context).textTheme.bodySmall;
    final elegido = _municipios.indexWhere(
      (m) => m.zona.departamento == widget.elegida?.departamento && m.zona.municipio == widget.elegida?.municipio,
    );
    final completa = _todos || elegido >= _aLaVista;
    return Column(
      crossAxisAlignment: CrossAxisAlignment.start,
      children: [
        ExcludeSemantics(
          child: _Fila(
            nombre: Text('Lugar', style: estilo),
            personas: Text('Personas', style: estilo),
            cuentan: Text('Cuentan', style: estilo),
          ),
        ),
        const Divider(),
        for (final municipio in completa ? _municipios : _municipios.take(_aLaVista)) ..._conLoDeAdentro(municipio, 0),
        if (_municipios.length > _aLaVista && elegido < _aLaVista)
          TextButton(
            onPressed: () => setState(() => _todos = !_todos),
            child: Text(
              _todos ? 'Ver menos' : 'Ver ${contar(_municipios.length - _aLaVista, 'municipio', 'municipios')} más',
            ),
          ),
      ],
    );
  }

  Iterable<Widget> _conLoDeAdentro(_Lugar lugar, int nivel) sync* {
    final textos = Theme.of(context).textTheme;
    final abierto = _abiertos.contains(lugar.zona);
    final elegido = widget.elegida == lugar.zona;
    yield Semantics(
      selected: elegido,
      child: InkWell(
        onTap: () => widget.alElegir(lugar.zona),
        borderRadius: BorderRadius.circular(6),
        child: Ink(
          decoration: BoxDecoration(
            color: elegido ? Colores.acentoSuave : null,
            borderRadius: BorderRadius.circular(6),
          ),
          child: _Fila(
            nivel: nivel,
            boton: lugar.dentro.isEmpty
                ? null
                : IconButton(
                    visualDensity: VisualDensity.compact,
                    tooltip: abierto ? 'Ocultar lo de ${lugar.nombre}' : 'Mostrar lo de ${lugar.nombre}',
                    onPressed: () => setState(() => _abiertos.remove(lugar.zona) || _abiertos.add(lugar.zona)),
                    icon: Icon(abierto ? Icons.expand_more : Icons.chevron_right, size: 20),
                  ),
            nombre: Column(
              crossAxisAlignment: CrossAxisAlignment.start,
              children: [
                Text(lugar.nombre, style: nivel == 0 ? textos.titleSmall : textos.bodyMedium),
                if (lugar.nota != null) Text(lugar.nota!, style: textos.bodySmall),
              ],
            ),
            personas: _numero(textos, lugar.personas, 'personas'),
            cuentan: _numero(textos, lugar.cuentan, 'cuentan'),
          ),
        ),
      ),
    );
    if (!abierto) return;
    for (final adentro in lugar.dentro) {
      yield* _conLoDeAdentro(adentro, nivel + 1);
    }
  }

  static Widget _numero(TextTheme textos, int numero, String nombre) => Text(
    cifra(numero),
    semanticsLabel: '$nombre: ${cifra(numero)}',
    style: textos.titleSmall?.copyWith(fontFeatures: cifrasAlineadas),
  );
}

class _Fila extends StatelessWidget {
  const _Fila({required this.nombre, required this.personas, required this.cuentan, this.boton, this.nivel = 0});

  final int nivel;
  final Widget? boton;
  final Widget nombre;
  final Widget personas;
  final Widget cuentan;

  @override
  Widget build(BuildContext context) => Padding(
    padding: EdgeInsets.only(left: 16.0 * nivel, top: 4, bottom: 4, right: 8),
    child: Row(
      children: [
        SizedBox(width: 36, child: boton),
        Expanded(child: nombre),
        const SizedBox(width: 8),
        SizedBox(
          width: 60,
          child: Align(alignment: Alignment.centerRight, child: personas),
        ),
        SizedBox(
          width: 64,
          child: Align(alignment: Alignment.centerRight, child: cuentan),
        ),
      ],
    ),
  );
}
