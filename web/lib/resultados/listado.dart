import 'package:material_ui/material_ui.dart';

import '../comun/estados.dart';
import '../comun/formatos.dart';
import '../comun/pedir_nombre.dart';
import '../comun/situaciones.dart';
import '../datos/api.dart';
import '../datos/modelos.dart';
import '../sesion/sesion.dart';
import '../tema.dart';
import 'corregir.dart';

/// Los registros, uno por uno y en orden de llegada, por páginas.
class Listado extends StatefulWidget {
  const Listado({
    required this.api,
    required this.campana,
    required this.alCambiar,
    required this.filtro,
    required this.total,
    required this.mostrarQuienEntrego,
    super.key,
  });

  final Api api;
  final Campana campana;

  /// Después de corregir algo, que puede cambiar todas las cuentas.
  final VoidCallback alCambiar;
  final FiltroApoyos filtro;
  final int total;

  /// En la vista individual sobra el nombre: todos los entregó la misma persona.
  final bool mostrarQuienEntrego;

  @override
  State<Listado> createState() => _ListadoState();
}

class _ListadoState extends State<Listado> {
  int _pagina = 0;
  late Future<List<Apoyo>> _apoyos = _pedir();

  Future<List<Apoyo>> _pedir() => widget.api.apoyos(widget.campana.id, widget.filtro, pagina: _pagina);

  void _irA(int pagina) => setState(() {
    _pagina = pagina;
    _apoyos = _pedir();
  });

  Future<void> _corregir(Apoyo apoyo) async {
    final mensajes = ScaffoldMessenger.of(context);
    final corregido = await corregirRegistro(context, widget.api, widget.campana.id, apoyo);
    if (corregido != null) _avisar(mensajes, 'Corregido: ${corregido.nombre}. ${corregido.advertencia ?? ''}');
  }

  Future<void> _ubicar(PuestoSinLocalidad puesto) async {
    final mensajes = ScaffoldMessenger.of(context);
    final suya = widget.campana.territorio?.localidad;
    final localidad = await pedirNombre(
      context,
      titulo: '¿En qué localidad queda ${puesto.puesto}?',
      etiqueta: 'Localidad',
      inicial: puesto.sugerida ?? '',
      detalle:
          'La Registraduría no lo dice. '
          '${puesto.sugerida == null ? '' : 'La que sale escrita viene de la lista de puestos: confírmala. '}'
          'Con decirlo una vez sirve para todos los que votan ahí.'
          '${suya == null ? '' : ' Cuentan si es $suya, la de la campaña.'}',
      accion: 'Guardar',
      guardar: (nombre) async {
        await widget.api.ubicarPuesto(widget.campana.id, puesto, nombre);
        return nombre.trim();
      },
    );
    if (localidad != null) _avisar(mensajes, '${puesto.puesto} quedó en $localidad.');
  }

  void _avisar(ScaffoldMessengerState mensajes, String mensaje) {
    mensajes
      ..hideCurrentSnackBar()
      ..showSnackBar(SnackBar(content: Text(mensaje)));
    widget.alCambiar();
  }

  /// Lo que se puede hacer con un registro ya confirmado.
  Widget? _botones(Apoyo apoyo) {
    if (!widget.campana.recibeCambios || !apoyo.estaConfirmado) return null;
    if (!Sesion.de(context).puede(Permiso.procesar)) return null;
    final estilo = TextButton.styleFrom(padding: EdgeInsets.zero, minimumSize: const Size(0, 36));
    return Wrap(
      spacing: 16,
      children: [
        if (apoyo.puestoSinLocalidad case final puesto?)
          TextButton(style: estilo, onPressed: () => _ubicar(puesto), child: const Text('Decir la localidad')),
        TextButton(style: estilo, onPressed: () => _corregir(apoyo), child: const Text('Corregir')),
      ],
    );
  }

  @override
  Widget build(BuildContext context) {
    if (widget.total == 0) return const SizedBox.shrink();
    return Esperar(
      dato: _apoyos,
      alReintentar: () => _irA(_pagina),
      construir: (context, apoyos) => LayoutBuilder(
        builder: (context, medidas) {
          final enTabla = medidas.maxWidth >= 720;
          return Column(
            crossAxisAlignment: CrossAxisAlignment.stretch,
            children: [
              if (enTabla) _Encabezado(mostrarQuienEntrego: widget.mostrarQuienEntrego),
              for (final apoyo in apoyos) ...[
                const Divider(),
                enTabla
                    ? _Fila(apoyo: apoyo, mostrarQuienEntrego: widget.mostrarQuienEntrego, botones: _botones(apoyo))
                    : _Tarjeta(apoyo: apoyo, mostrarQuienEntrego: widget.mostrarQuienEntrego, botones: _botones(apoyo)),
              ],
              const Divider(),
              _Paginas(pagina: _pagina, enEsta: apoyos.length, total: widget.total, alIr: _irA),
            ],
          );
        },
      ),
    );
  }
}

/// Reparte el ancho igual en el encabezado y en cada fila, para que las columnas coincidan.
class _Columnas extends StatelessWidget {
  const _Columnas({
    required this.cedula,
    required this.persona,
    required this.entrega,
    required this.situacion,
    required this.vertical,
  });

  final Widget cedula;
  final Widget persona;
  final Widget entrega;
  final Widget situacion;
  final double vertical;

  @override
  Widget build(BuildContext context) => Padding(
    padding: EdgeInsets.symmetric(vertical: vertical),
    child: Row(
      crossAxisAlignment: CrossAxisAlignment.start,
      spacing: 16,
      children: [
        SizedBox(width: 128, child: cedula),
        Expanded(flex: 4, child: persona),
        Expanded(flex: 4, child: entrega),
        Expanded(flex: 6, child: situacion),
      ],
    ),
  );
}

class _Encabezado extends StatelessWidget {
  const _Encabezado({required this.mostrarQuienEntrego});

  final bool mostrarQuienEntrego;

  @override
  Widget build(BuildContext context) {
    final estilo = Theme.of(context).textTheme.bodySmall;
    return _Columnas(
      vertical: 8,
      cedula: Text('Cédula', style: estilo),
      persona: Text('Persona', style: estilo),
      entrega: Text(mostrarQuienEntrego ? 'Entregado por' : 'Entregado el', style: estilo),
      situacion: Text('Situación', style: estilo),
    );
  }
}

class _Fila extends StatelessWidget {
  const _Fila({required this.apoyo, required this.mostrarQuienEntrego, required this.botones});

  final Apoyo apoyo;
  final bool mostrarQuienEntrego;
  final Widget? botones;

  @override
  Widget build(BuildContext context) => _Columnas(
    vertical: 10,
    cedula: _Cedula(apoyo),
    persona: _Persona(apoyo),
    entrega: _Entrega(apoyo, mostrarQuien: mostrarQuienEntrego),
    situacion: _Explicacion(apoyo, botones: botones),
  );
}

class _Tarjeta extends StatelessWidget {
  const _Tarjeta({required this.apoyo, required this.mostrarQuienEntrego, required this.botones});

  final Apoyo apoyo;
  final bool mostrarQuienEntrego;
  final Widget? botones;

  @override
  Widget build(BuildContext context) => Padding(
    padding: const EdgeInsets.symmetric(vertical: 12),
    child: Column(
      crossAxisAlignment: CrossAxisAlignment.start,
      spacing: 4,
      children: [
        _Persona(apoyo),
        _Cedula(apoyo),
        Text(
          'Entregado ${mostrarQuienEntrego ? 'por ${apoyo.entregadoPor} ' : ''}el ${lugar(apoyo.procedencia)}',
          style: Theme.of(context).textTheme.bodySmall,
        ),
        _Explicacion(apoyo, botones: botones),
      ],
    ),
  );
}

class _Cedula extends StatelessWidget {
  const _Cedula(this.apoyo);

  final Apoyo apoyo;

  @override
  Widget build(BuildContext context) {
    final cedula = apoyo.cedula;
    if (cedula != null) {
      return SelectableText(cedulaConPuntos(cedula), style: const TextStyle(fontFeatures: cifrasAlineadas));
    }
    final leida = apoyo.cedulaLeida.trim();
    return Text(leida.isEmpty ? 'No se leyó' : 'Se leyó $leida', style: Theme.of(context).textTheme.bodySmall);
  }
}

class _Persona extends StatelessWidget {
  const _Persona(this.apoyo);

  final Apoyo apoyo;

  @override
  Widget build(BuildContext context) {
    final textos = Theme.of(context).textTheme;
    final extras = [?apoyo.puestoReportado, if (apoyo.celular case final celular?) 'Cel. $celular'];
    return Column(
      crossAxisAlignment: CrossAxisAlignment.start,
      children: [
        Text(apoyo.nombre ?? 'Nombre sin leer', style: textos.titleSmall),
        if (extras.isNotEmpty) Text(extras.join(', '), style: textos.bodySmall),
      ],
    );
  }
}

class _Entrega extends StatelessWidget {
  const _Entrega(this.apoyo, {required this.mostrarQuien});

  final Apoyo apoyo;
  final bool mostrarQuien;

  @override
  Widget build(BuildContext context) => Column(
    crossAxisAlignment: CrossAxisAlignment.start,
    children: [
      if (mostrarQuien) Text(apoyo.entregadoPor),
      Text(lugar(apoyo.procedencia), style: Theme.of(context).textTheme.bodySmall),
    ],
  );
}

class _Explicacion extends StatelessWidget {
  const _Explicacion(this.apoyo, {required this.botones});

  final Apoyo apoyo;
  final Widget? botones;

  @override
  Widget build(BuildContext context) => Column(
    crossAxisAlignment: CrossAxisAlignment.start,
    spacing: 4,
    children: [
      EtiquetaSituacion(apoyo.situacion),
      if (apoyo.advertencia case final texto?) Text(texto, style: Theme.of(context).textTheme.bodySmall),
      ?botones,
    ],
  );
}

class _Paginas extends StatelessWidget {
  const _Paginas({required this.pagina, required this.enEsta, required this.total, required this.alIr});

  final int pagina;
  final int enEsta;
  final int total;
  final ValueChanged<int> alIr;

  @override
  Widget build(BuildContext context) {
    final desde = pagina * Api.registrosPorPagina;
    final hasta = desde + enEsta;
    return Padding(
      padding: const EdgeInsets.symmetric(vertical: 8),
      child: Row(
        mainAxisAlignment: MainAxisAlignment.end,
        children: [
          Text('${cifra(desde + 1)} a ${cifra(hasta)} de ${cifra(total)}'),
          const SizedBox(width: 8),
          IconButton(
            tooltip: 'Página anterior',
            onPressed: pagina == 0 ? null : () => alIr(pagina - 1),
            icon: const Icon(Icons.chevron_left),
          ),
          IconButton(
            tooltip: 'Página siguiente',
            onPressed: hasta >= total ? null : () => alIr(pagina + 1),
            icon: const Icon(Icons.chevron_right),
          ),
        ],
      ),
    );
  }
}
