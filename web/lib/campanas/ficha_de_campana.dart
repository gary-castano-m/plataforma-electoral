import 'package:material_ui/material_ui.dart';

import '../comun/dialogo_de_guardar.dart';
import '../datos/api.dart';
import '../datos/modelos.dart';
import '../presentacion/presentacion.dart';
import '../tema.dart';
import 'lugares.dart';

/// Lo que se le pregunta a un candidato para armar su campaña, o para cambiarla si se da [campana]. Devuelve la
/// campaña guardada, o `null` si la persona cancela.
Future<Campana?> pedirFicha(BuildContext context, Api api, {Campana? campana}) => showDialog<Campana>(
  context: context,
  builder: (_) => _FichaDeCampana(api: api, campana: campana),
);

/// Para una coalición, para quien va por firmas o si el del partido no convence.
const _otrosColores = {
  '#1F4E79': 'Azul',
  '#1C8FA8': 'Turquesa',
  '#2E7D32': 'Verde',
  '#F2B700': 'Amarillo',
  '#EF6C00': 'Naranja',
  '#C8102E': 'Rojo',
  '#AD1457': 'Fucsia',
  '#6A2C91': 'Morado',
  '#2B3340': 'Gris oscuro',
};

class _FichaDeCampana extends StatefulWidget {
  const _FichaDeCampana({required this.api, required this.campana});

  final Api api;
  final Campana? campana;

  @override
  State<_FichaDeCampana> createState() => _FichaDeCampanaState();
}

class _FichaDeCampanaState extends State<_FichaDeCampana> {
  late final _antes = widget.campana;
  late Cargo? _cargo = _antes?.territorio?.cargo ?? Cargo.delNombre(_antes?.nombre ?? '');
  late final _candidato = TextEditingController(text: _antes?.candidato ?? _candidatoDelNombre(_antes?.nombre));
  late String? _departamento = _antes?.territorio?.departamento ?? 'Bolívar';
  late final _municipio = TextEditingController(text: _antes?.territorio?.municipio);
  late final _localidad = TextEditingController(text: _antes?.territorio?.localidad);
  final _focoMunicipio = FocusNode();
  final _focoLocalidad = FocusNode();
  late TipoAval? _tipoAval = _antes?.aval?.tipo;
  late Partido? _partido = _antes?.aval?.partido;
  late final _agrupacion = TextEditingController(text: _antes?.aval?.agrupacion);

  /// El escogido a mano. `null` para usar el del partido.
  late String? _color = _antes?.colorElegido;

  late Future<List<Partido>> _partidos = widget.api.partidos();

  /// "Eva Gil", de una campaña que se llama "Edil - Eva Gil".
  static String? _candidatoDelNombre(String? campana) => switch (campana?.split(' - ')) {
    [final cargo, ...final resto] when resto.isNotEmpty && Cargo.delNombre(cargo) != null => resto.join(' - '),
    _ => null,
  };

  @override
  void dispose() {
    for (final campo in [_candidato, _municipio, _localidad, _agrupacion]) {
      campo.dispose();
    }
    _focoMunicipio.dispose();
    _focoLocalidad.dispose();
    super.dispose();
  }

  /// Casi todas las campañas son de Cartagena. Solo si está vacío: lo que ya se escribió no se toca.
  void _proponerMunicipio() {
    if (_departamento == 'Bolívar' && _municipio.text.trim().isEmpty) _municipio.text = 'Cartagena';
  }

  /// `null` mientras falte algo.
  Ficha? get _ficha {
    final (cargo, departamento) = (_cargo, _departamento);
    final escritos = [
      _candidato,
      if (cargo?.pideMunicipio ?? false) _municipio,
      if (cargo == Cargo.edil) _localidad,
      if (_tipoAval == TipoAval.coalicion || _tipoAval == TipoAval.firmas) _agrupacion,
    ];
    if (cargo == null || departamento == null || escritos.any((campo) => campo.text.trim().isEmpty)) return null;
    return Ficha(
      candidato: _candidato.text,
      territorio: Territorio(
        cargo: cargo,
        departamento: departamento,
        municipio: cargo.pideMunicipio ? _municipio.text : null,
        localidad: cargo == Cargo.edil ? _localidad.text : null,
      ),
      aval: switch (_tipoAval) {
        null => null,
        TipoAval.partido => Aval(tipo: TipoAval.partido, partido: _partido),
        final tipo => Aval(tipo: tipo, agrupacion: _agrupacion.text),
      },
      color: _color,
    );
  }

  Future<Campana> _guardar(Ficha ficha) => switch (_antes) {
    null => widget.api.crearCampana(ficha),
    final antes => widget.api.cambiarFicha(antes.id, ficha),
  };

  /// Al cambiar de respaldo vuelve a mandar el color del partido.
  void _respaldar(TipoAval? tipo, [Partido? partido]) => setState(() {
    _tipoAval = tipo;
    _partido = partido;
    _color = null;
  });

  @override
  Widget build(BuildContext context) => ListenableBuilder(
    listenable: Listenable.merge([_candidato, _municipio, _localidad, _agrupacion]),
    builder: (context, _) {
      final ficha = _ficha;
      return DialogoDeGuardar<Campana>(
        titulo: _antes == null ? 'Nueva campaña' : 'Ficha del candidato',
        accion: _antes == null ? 'Crear' : 'Guardar',
        guardar: ficha == null ? null : () => _guardar(ficha),
        campos: (guardar) => [
          DropdownMenu<Cargo>(
            expandedInsets: EdgeInsets.zero,
            label: const Text('¿Para qué cargo es la campaña?'),
            initialSelection: _cargo,
            requestFocusOnTap: false,
            dropdownMenuEntries: [for (final c in Cargo.values) DropdownMenuEntry(value: c, label: c.nombre)],
            onSelected: (elegido) => setState(() {
              _cargo = elegido;
              _proponerMunicipio();
            }),
          ),
          _texto(_candidato, 'Nombre del candidato', guardar),
          DropdownMenu<String>(
            expandedInsets: EdgeInsets.zero,
            menuHeight: 320,
            label: const Text('Departamento'),
            initialSelection: _departamento,
            requestFocusOnTap: false,
            dropdownMenuEntries: [
              for (final d in {...departamentos, ?_antes?.territorio?.departamento})
                DropdownMenuEntry(value: d, label: d),
            ],
            onSelected: (elegido) => setState(() => _departamento = elegido),
          ),
          if (_cargo?.pideMunicipio ?? false)
            _lugar(_municipio, _focoMunicipio, 'Municipio', municipiosDe(_departamento)),
          if (_cargo == Cargo.edil) _lugar(_localidad, _focoLocalidad, 'Localidad', localidadesDe(_municipio.text)),
          FutureBuilder(future: _partidos, builder: (context, foto) => _respaldo(foto)),
          if (_tipoAval == TipoAval.coalicion) _texto(_agrupacion, 'Nombre de la coalición', guardar),
          if (_tipoAval == TipoAval.firmas) _texto(_agrupacion, 'Nombre del grupo que recoge las firmas', guardar),
          _colores(),
          if (_cargo != null && _candidato.text.trim().isNotEmpty)
            _Muestra(
              nombre: '${_cargo!.nombre} - ${_candidato.text.trim()}',
              // El candidato no tiene por qué ver el aviso de las carpetas.
              nombreAnterior: Presentacion.de(context).campanaId == null ? _antes?.nombre : null,
              color: ColorDeCampana.de(_color ?? _partido?.color),
            ),
        ],
      );
    },
  );

  Widget _texto(TextEditingController controlador, String nombre, VoidCallback guardar) => TextField(
    key: ValueKey(controlador),
    controller: controlador,
    textCapitalization: TextCapitalization.words,
    onEditingComplete: guardar,
    decoration: InputDecoration(labelText: nombre),
  );

  /// Se escoge o se escribe: la lista no trae todos los lugares del país.
  Widget _lugar(TextEditingController controlador, FocusNode foco, String nombre, List<String> opciones) =>
      Autocomplete<String>(
        key: ValueKey(controlador),
        textEditingController: controlador,
        focusNode: foco,
        optionsBuilder: (escrito) => buscarLugar(opciones, escrito.text),
        fieldViewBuilder: (_, controlador, foco, elegir) => TextField(
          controller: controlador,
          focusNode: foco,
          textCapitalization: TextCapitalization.words,
          onSubmitted: (_) => elegir(),
          decoration: InputDecoration(labelText: nombre),
        ),
      );

  Widget _respaldo(AsyncSnapshot<List<Partido>> foto) {
    // El que ya tenía sigue ahí aunque haya perdido la personería y no salga en la lista.
    final partidos = {
      for (final p in [...?foto.data, ?_antes?.aval?.partido]) p.codigo: p,
    };
    return Column(
      crossAxisAlignment: CrossAxisAlignment.start,
      children: [
        DropdownMenu<String>(
          // La lista llega después de abrir: sin otra llave, no mostraría el que ya estaba elegido.
          key: ValueKey(foto.connectionState),
          expandedInsets: EdgeInsets.zero,
          menuHeight: 360,
          label: const Text('Partido político'),
          initialSelection: _partido?.codigo ?? _tipoAval?.name ?? '',
          requestFocusOnTap: false,
          helperText: _partido?.nota,
          dropdownMenuEntries: [
            const DropdownMenuEntry(value: '', label: 'Todavía no se sabe'),
            for (final p in partidos.values)
              DropdownMenuEntry(
                value: p.codigo,
                label: p.nombre,
                leadingIcon: p.color == null
                    ? const Icon(Icons.circle_outlined, size: 16)
                    : Icon(Icons.circle, size: 16, color: ColorDeCampana.de(p.color)!.fondo),
              ),
            DropdownMenuEntry(value: TipoAval.coalicion.name, label: 'Una coalición'),
            DropdownMenuEntry(value: TipoAval.firmas.name, label: 'Va por firmas, sin partido'),
          ],
          onSelected: (elegido) => switch (partidos[elegido]) {
            final partido? => _respaldar(TipoAval.partido, partido),
            _ => _respaldar(TipoAval.values.asNameMap()[elegido]),
          },
        ),
        if (foto.hasError && foto.connectionState == ConnectionState.done)
          TextButton(
            onPressed: () => setState(() => _partidos = widget.api.partidos()),
            child: const Text('No cargó la lista de partidos. Intentar otra vez'),
          ),
      ],
    );
  }

  Widget _colores() => Column(
    crossAxisAlignment: CrossAxisAlignment.start,
    spacing: 8,
    children: [
      Text('Color de la interfaz', style: Theme.of(context).textTheme.titleSmall),
      Wrap(
        spacing: 4,
        runSpacing: 4,
        children: [
          _circulo(null, _partido?.color == null ? 'Neutro' : 'El del partido', _partido?.color),
          // El del partido puede ser uno de estos: escogerlo a mano lo deja fijo.
          for (final MapEntry(key: codigo, value: nombre) in _otrosColores.entries) _circulo(codigo, nombre, codigo),
          if (_color case final otro? when !_otrosColores.containsKey(otro)) _circulo(otro, 'El que tenía', otro),
        ],
      ),
    ],
  );

  Widget _circulo(String? valor, String nombre, String? muestra) {
    final color = ColorDeCampana.de(muestra) ?? const ColorDeCampana(Colores.papel);
    final elegido = _color == valor;
    return Semantics(
      selected: elegido,
      child: IconButton(
        tooltip: nombre,
        onPressed: () => setState(() => _color = valor),
        icon: DecoratedBox(
          decoration: BoxDecoration(
            color: color.fondo,
            shape: BoxShape.circle,
            border: Border.all(color: Theme.of(context).colorScheme.outline),
          ),
          child: SizedBox.square(
            dimension: 28,
            child: elegido ? Icon(Icons.check, size: 18, color: color.encima) : null,
          ),
        ),
      ),
    );
  }
}

/// Cómo va a quedar la barra de arriba.
class _Muestra extends StatelessWidget {
  const _Muestra({required this.nombre, required this.nombreAnterior, required this.color});

  final String nombre;
  final String? nombreAnterior;
  final ColorDeCampana? color;

  @override
  Widget build(BuildContext context) {
    final textos = Theme.of(context).textTheme;
    final cambia = nombreAnterior != null && nombre != nombreAnterior;
    return Column(
      crossAxisAlignment: CrossAxisAlignment.stretch,
      spacing: 8,
      children: [
        Text('Así se verá arriba', style: textos.titleSmall),
        DecoratedBox(
          decoration: BoxDecoration(
            color: color?.fondo ?? Colores.papel,
            borderRadius: BorderRadius.circular(8),
            border: Border.all(color: Colores.linea),
          ),
          child: Padding(
            padding: const EdgeInsets.all(14),
            child: Text(nombre, style: textos.titleMedium?.copyWith(color: color?.encima)),
          ),
        ),
        if (cambia)
          Text(
            'Antes se llamaba "$nombreAnterior". Si ya tiene una carpeta de listados, cámbiale el nombre también.',
            style: textos.bodySmall,
          ),
      ],
    );
  }
}
