import 'package:material_ui/material_ui.dart';

import '../comun/dialogo_de_guardar.dart';
import '../datos/api.dart';
import '../datos/modelos.dart';

/// Inscribe a un líder. Con [padre] es un sublíder suyo y con [grupo] entra a ese grupo; sin ninguno, se pregunta para
/// quién trabaja. Devuelve `null` si la persona cancela.
Future<({String id, String mensaje})?> inscribirLider(
  BuildContext context,
  Api api,
  String campanaId,
  Estructura estructura, {
  Lider? padre,
  Grupo? grupo,
  String nombre = '',
  String cedula = '',
  String celular = '',
}) => showDialog(
  context: context,
  builder: (_) => _DialogoInscribir(
    api: api,
    campanaId: campanaId,
    estructura: estructura,
    padre: padre,
    grupo: grupo,
    datos: _DatosEscritos(nombre: nombre, cedula: cedula, celular: celular),
  ),
);

/// Completa la cédula, el celular y el apodo de uno ya inscrito. Devuelve `true` si guardó.
Future<bool?> completarDatos(BuildContext context, Api api, String campanaId, Lider lider) => showDialog<bool>(
  context: context,
  builder: (_) => _DialogoDatos(api: api, campanaId: campanaId, lider: lider),
);

class _DatosEscritos {
  _DatosEscritos({String? nombre, String? cedula, String? celular, String? apodo})
    : nombre = TextEditingController(text: nombre),
      cedula = TextEditingController(text: cedula),
      celular = TextEditingController(text: celular),
      apodo = TextEditingController(text: apodo);

  final TextEditingController nombre;
  final TextEditingController cedula;
  final TextEditingController celular;
  final TextEditingController apodo;

  List<TextEditingController> get todos => [nombre, cedula, celular, apodo];

  void dispose() {
    for (final campo in todos) {
      campo.dispose();
    }
  }

  List<Widget> opcionales(VoidCallback guardar) => [
    for (final (campo, etiqueta, teclado) in [
      (cedula, 'Cédula (opcional)', TextInputType.number),
      (celular, 'Celular (opcional)', TextInputType.phone),
      (apodo, 'Apodo (opcional)', TextInputType.name),
    ])
      TextField(
        controller: campo,
        keyboardType: teclado,
        onEditingComplete: guardar,
        selectAllOnFocus: false,
        decoration: InputDecoration(labelText: etiqueta),
      ),
  ];
}

class _DialogoInscribir extends StatefulWidget {
  const _DialogoInscribir({
    required this.api,
    required this.campanaId,
    required this.estructura,
    required this.padre,
    required this.grupo,
    required this.datos,
  });

  final Api api;
  final String campanaId;
  final Estructura estructura;
  final Lider? padre;
  final Grupo? grupo;
  final _DatosEscritos datos;

  @override
  State<_DialogoInscribir> createState() => _DialogoInscribirState();
}

class _DialogoInscribirState extends State<_DialogoInscribir> {
  late final _datos = widget.datos;
  late Lider? _padre = widget.padre;

  /// El backend preguntó si no será uno que ya está. Guardar otra vez es responder que no.
  bool _yaPregunto = false;

  /// Lo que estaba escrito cuando preguntó: si cambia, la pregunta ya no vale.
  String _escrito = '';

  String get _loEscrito => [for (final campo in _datos.todos) campo.text, _padre?.id].join('\n');

  @override
  void dispose() {
    _datos.dispose();
    super.dispose();
  }

  Future<({String id, String mensaje})> _inscribir() async {
    final nombre = _datos.nombre.text.trim();
    final String id;
    try {
      id = await widget.api.crearLider(
        widget.campanaId,
        nombre,
        padreId: _padre?.id,
        cedula: _datos.cedula.text,
        celular: _datos.celular.text,
        apodo: _datos.apodo.text,
        esOtraPersona: _yaPregunto && _escrito == _loEscrito,
      );
    } on ErrorDeApi catch (error) {
      if (error.esConflicto && mounted) {
        setState(() {
          _yaPregunto = true;
          _escrito = _loEscrito;
        });
      }
      rethrow;
    }
    final grupo = widget.grupo;
    if (grupo == null) return (id: id, mensaje: 'Se inscribió a $nombre.');
    try {
      await widget.api.cambiarDeGrupo(widget.campanaId, id, grupo.id);
      return (id: id, mensaje: 'Se inscribió a $nombre en ${grupo.nombre}.');
    } on ErrorDeApi catch (error) {
      // Ya quedó inscrito: mostrarlo como error haría que lo inscribieran dos veces.
      return (id: id, mensaje: 'Se inscribió a $nombre, pero no entró al grupo. ${error.mensaje}');
    }
  }

  @override
  Widget build(BuildContext context) => ListenableBuilder(
    listenable: Listenable.merge(_datos.todos),
    builder: (context, _) => DialogoDeGuardar(
      titulo: switch ((widget.padre, widget.grupo)) {
        (final padre?, _) => 'Nuevo sublíder de ${padre.nombre}',
        (_, final grupo?) => 'Nuevo líder de ${grupo.nombre}',
        _ => 'Inscribir a un líder',
      },
      accion: _yaPregunto && _escrito == _loEscrito ? 'Es otra persona, inscribirla' : 'Inscribir',
      guardar: _datos.nombre.text.trim().isEmpty ? null : _inscribir,
      campos: (guardar) => [
        TextField(
          controller: _datos.nombre,
          autofocus: true,
          textCapitalization: TextCapitalization.words,
          onEditingComplete: guardar,
          selectAllOnFocus: false,
          decoration: const InputDecoration(labelText: 'Nombre'),
        ),
        if (widget.padre == null && widget.grupo == null && widget.estructura.porId.isNotEmpty)
          DropdownMenu<Lider?>(
            expandedInsets: EdgeInsets.zero,
            label: const Text('Trabaja para'),
            initialSelection: _padre,
            menuHeight: 320,
            dropdownMenuEntries: [
              const DropdownMenuEntry(value: null, label: 'Nadie: es líder'),
              for (final l in widget.estructura.porId.values) DropdownMenuEntry(value: l, label: l.nombre),
            ],
            onSelected: (elegido) => setState(() => _padre = elegido),
          ),
        ..._datos.opcionales(guardar),
      ],
    ),
  );
}

class _DialogoDatos extends StatefulWidget {
  const _DialogoDatos({required this.api, required this.campanaId, required this.lider});

  final Api api;
  final String campanaId;
  final Lider lider;

  @override
  State<_DialogoDatos> createState() => _DialogoDatosState();
}

class _DialogoDatosState extends State<_DialogoDatos> {
  late final _datos = _DatosEscritos(
    cedula: widget.lider.cedula,
    celular: widget.lider.celular,
    apodo: widget.lider.apodo,
  );

  @override
  void dispose() {
    _datos.dispose();
    super.dispose();
  }

  Future<bool> _guardar() async {
    // Primero la cédula, que es la que puede no aceptarse: así no queda guardada solo una parte.
    if (_datos.cedula.text.trim() != (widget.lider.cedula ?? '')) {
      await widget.api.anotarCedula(widget.campanaId, widget.lider.id, _datos.cedula.text);
    }
    await widget.api.anotarContacto(
      widget.campanaId,
      widget.lider.id,
      celular: _datos.celular.text,
      apodo: _datos.apodo.text,
    );
    return true;
  }

  @override
  Widget build(BuildContext context) => DialogoDeGuardar(
    titulo: 'Datos de ${widget.lider.nombre}',
    detalle: 'Ninguno es obligatorio. Sirven para reconocerlo la próxima vez que traiga un listado.',
    accion: 'Guardar',
    guardar: _guardar,
    campos: _datos.opcionales,
  );
}
