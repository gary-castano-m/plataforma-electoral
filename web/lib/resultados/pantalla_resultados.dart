import 'package:go_router/go_router.dart';
import 'package:material_ui/material_ui.dart';
import 'package:url_launcher/url_launcher.dart';

import '../comun/datos_campana.dart';
import '../comun/estados.dart';
import '../comun/formatos.dart';
import '../comun/marco.dart';
import '../comun/situaciones.dart';
import '../datos/api.dart';
import '../datos/modelos.dart';
import '../presentacion/presentacion.dart';
import '../sesion/sesion.dart';
import '../tema.dart';
import 'acciones.dart';
import 'arbol.dart';
import 'escoger_ramas.dart';
import 'listado.dart';
import 'medicion.dart';
import 'reevaluar.dart';
import 'resumen.dart';
import 'seleccion.dart';

/// Los resultados de la campaña: a la izquierda se elige de quién, a la derecha se ve.
class PantallaResultados extends StatelessWidget {
  const PantallaResultados({
    required this.api,
    required this.campanaId,
    required this.seleccion,
    this.situacion,
    this.zona,
    super.key,
  });

  final Api api;
  final String campanaId;
  final Seleccion seleccion;

  /// Si no es `null`, el listado muestra solo los registros que quedaron así.
  final Situacion? situacion;

  /// Si no es `null`, el listado muestra solo los que votan ahí.
  final Zona? zona;

  @override
  Widget build(BuildContext context) => DatosCampana(
    api: api,
    campanaId: campanaId,
    construir: (campana, estructura, version, actualizar) {
      void elegir(Seleccion nueva) => context.go(nueva.ruta(campanaId, 'resultados'));

      final sesion = Sesion.de(context);
      final Widget cuerpo;
      if (estructura.porId.isEmpty) {
        cuerpo = Aviso(
          icono: Icons.group_outlined,
          titulo: 'Esta campaña todavía no tiene líderes',
          detalle: sesion.puede(Permiso.procesar)
              ? 'Agrega el primero para poder subir lo que entregue.'
              : sesion.puede(Permiso.recibir)
              ? 'En Documentos inscribes al primero y subes lo que entregue.'
              : 'Cuando entreguen el primer listado, aquí salen los resultados.',
          accion: campana.recibeCambios && sesion.puede(Permiso.procesar)
              ? Acciones(
                  api: api,
                  campana: campana,
                  estructura: estructura,
                  seleccion: const Seleccion.campana(),
                  alCambiar: actualizar,
                  soloFicha: Presentacion.de(context).campanaId != null,
                )
              : null,
        );
      } else {
        cuerpo = BuscarPorReevaluar(
          key: ValueKey(version),
          api: api,
          campanaId: campanaId,
          construir: (porReevaluar) => LayoutBuilder(
            builder: (context, medidas) {
              final detalle = _Detalle(
                // Al cambiar de líder o actualizar empieza de cero: arriba y en la primera página.
                key: ValueKey((seleccion, version)),
                api: api,
                campana: campana,
                estructura: estructura,
                seleccion: seleccion,
                situacion: situacion,
                zona: zona,
                porReevaluar: porReevaluar,
                alElegir: elegir,
                alCambiar: actualizar,
              );
              if (medidas.maxWidth < anchoDeDosPaneles) return detalle;
              return Row(
                crossAxisAlignment: CrossAxisAlignment.stretch,
                children: [
                  SizedBox(
                    width: 320,
                    child: Material(
                      color: Colores.papel,
                      child: Arbol(
                        estructura: estructura,
                        seleccion: seleccion,
                        alElegir: elegir,
                        porReevaluar: porReevaluar,
                      ),
                    ),
                  ),
                  const VerticalDivider(width: 1),
                  Expanded(child: detalle),
                ],
              );
            },
          ),
        );
      }
      return Marco(
        api: api,
        version: version,
        campana: campana,
        seccion: Seccion.resultados,
        seleccion: seleccion,
        porRevisar: estructura.totales.porRevisar,
        alActualizar: actualizar,
        cuerpo: cuerpo,
      );
    },
  );
}

class _Detalle extends StatefulWidget {
  const _Detalle({
    required this.api,
    required this.campana,
    required this.estructura,
    required this.seleccion,
    required this.situacion,
    required this.zona,
    required this.porReevaluar,
    required this.alElegir,
    required this.alCambiar,
    super.key,
  });

  final Api api;
  final Campana campana;
  final Estructura estructura;
  final Seleccion seleccion;
  final Situacion? situacion;
  final Zona? zona;
  final List<PorReevaluar> porReevaluar;
  final ValueChanged<Seleccion> alElegir;
  final VoidCallback alCambiar;

  String get campanaId => campana.id;

  @override
  State<_Detalle> createState() => _DetalleState();
}

class _DetalleState extends State<_Detalle> {
  final _tituloDelListado = GlobalKey();

  /// Se pide una vez por selección: filtrar el listado no cambia los motivos.
  late Future<Explicacion> _explicacion = _pedirExplicacion();

  Future<Explicacion> _pedirExplicacion() async {
    if (widget.seleccion.totales(widget.estructura) == null) {
      return const Explicacion(restas: [], archivosRepetidos: []);
    }
    return widget.api.explicacion(widget.campanaId, widget.seleccion.filtro());
  }

  /// También una vez por selección: es la misma para todas las zonas.
  late Future<Medicion> _medicion = _pedirMedicion();

  Future<Medicion> _pedirMedicion() => widget.api.medicion(widget.campanaId, widget.seleccion.filtro());

  void _medirOtraVez() => setState(() {
    _medicion = _pedirMedicion();
  });

  /// Uno u otro: la situación y la zona se reemplazan, para que la cantidad del listado siempre sea la que se tocó.
  void _filtrar({Situacion? situacion, Zona? zona}) {
    context.go(widget.seleccion.ruta(widget.campanaId, 'resultados', situacion: situacion, zona: zona));
    if (situacion == null && zona == null) return;
    // El listado puede quedar fuera de la vista: sin esto, al tocar un color parecería que no pasó nada.
    WidgetsBinding.instance.addPostFrameCallback((_) {
      final titulo = _tituloDelListado.currentContext;
      if (titulo != null) Scrollable.ensureVisible(titulo, duration: const Duration(milliseconds: 250));
    });
  }

  Future<void> _elegirEnHoja(BuildContext context) async {
    final elegida = await showModalBottomSheet<Seleccion>(
      context: context,
      isScrollControlled: true,
      showDragHandle: true,
      builder: (hoja) => SizedBox(
        height: MediaQuery.sizeOf(hoja).height * .8,
        child: Arbol(
          estructura: widget.estructura,
          seleccion: widget.seleccion,
          alElegir: (nueva) => Navigator.pop(hoja, nueva),
          porReevaluar: widget.porReevaluar,
        ),
      ),
    );
    if (elegida != null) widget.alElegir(elegida);
  }

  @override
  Widget build(BuildContext context) {
    final _Detalle(:api, :campanaId, :estructura, :seleccion, :situacion, :zona, :alElegir) = widget;
    final totales = seleccion.totales(estructura);
    if (totales == null) {
      return Aviso(
        icono: Icons.search_off,
        titulo: 'Ese líder o grupo no está en esta campaña',
        detalle: 'Puede que el enlace sea viejo.',
        accion: FilledButton(
          onPressed: () => alElegir(const Seleccion.campana()),
          child: const Text('Ver toda la campaña'),
        ),
      );
    }
    final angosto = MediaQuery.sizeOf(context).width < anchoDeDosPaneles;
    final lider = estructura.porId[seleccion.liderId];
    final presentando = Presentacion.de(context).campanaId != null;
    final procesa = Sesion.de(context).puede(Permiso.procesar);
    Widget listado(int total) => Listado(
      // Con otro filtro se empieza en la primera página.
      key: ValueKey((situacion, zona)),
      api: api,
      campana: widget.campana,
      alCambiar: widget.alCambiar,
      filtro: seleccion.filtro(situacion: situacion, zona: zona),
      total: total,
      mostrarQuienEntrego: lider == null || (lider.tieneSublideres && seleccion.vista == Vista.grupal),
    );
    return SingleChildScrollView(
      padding: EdgeInsets.symmetric(horizontal: angosto ? 16 : 32, vertical: 24),
      child: Align(
        alignment: Alignment.topLeft,
        child: ConstrainedBox(
          constraints: const BoxConstraints(maxWidth: 1080),
          child: Column(
            crossAxisAlignment: CrossAxisAlignment.stretch,
            children: [
              if (angosto)
                Padding(
                  padding: const EdgeInsets.only(bottom: 16),
                  child: Align(
                    alignment: Alignment.centerLeft,
                    child: OutlinedButton.icon(
                      onPressed: () => _elegirEnHoja(context),
                      icon: const Icon(Icons.account_tree_outlined, size: 18),
                      label: const Text('Elegir grupo o líder'),
                    ),
                  ),
                ),
              _Titulo(campana: widget.campana, estructura: estructura, seleccion: seleccion, alElegir: alElegir),
              if (lider != null && lider.tieneSublideres) ...[
                const SizedBox(height: 16),
                _CambioDeVista(lider: lider, vista: seleccion.vista, alElegir: alElegir),
              ],
              if (procesa && widget.campana.recibeCambios && (!presentando || seleccion.esCampana)) ...[
                const SizedBox(height: 16),
                Acciones(
                  api: api,
                  campana: widget.campana,
                  estructura: estructura,
                  seleccion: seleccion,
                  alCambiar: widget.alCambiar,
                  soloFicha: presentando,
                ),
              ],
              // Lo ven todos, también al presentar: trae lo mismo que esta pantalla.
              if (totales.entregados > 0) ...[
                const SizedBox(height: 12),
                Wrap(
                  spacing: 12,
                  runSpacing: 8,
                  children: [
                    OutlinedButton.icon(
                      onPressed: () =>
                          launchUrl(api.reporte(campanaId, seleccion.filtro()), webOnlyWindowName: '_blank'),
                      icon: const Icon(Icons.picture_as_pdf_outlined, size: 18),
                      label: const Text('Reporte en PDF'),
                    ),
                    // Llevan nombres y cédulas: no son para el candidato, ni para sacarlos mientras está mirando.
                    if (procesa && !presentando)
                      OutlinedButton.icon(
                        onPressed: () => escogerRamas(
                          context,
                          api: api,
                          campana: widget.campana,
                          estructura: estructura,
                          seleccion: seleccion,
                        ),
                        icon: const Icon(Icons.account_tree_outlined, size: 18),
                        label: const Text('Detallado con filtros'),
                      ),
                    if (procesa && !presentando && lider != null && lider.propio.entregados > 0)
                      OutlinedButton.icon(
                        onPressed: () =>
                            launchUrl(api.reporteDeLider(campanaId, lider.id), webOnlyWindowName: '_blank'),
                        icon: const Icon(Icons.format_list_numbered, size: 18),
                        label: const Text('Detallado solo de lo suyo'),
                      ),
                  ],
                ),
              ],
              const SizedBox(height: 20),
              ConstrainedBox(
                constraints: const BoxConstraints(maxWidth: 760),
                child: Resumen(
                  totales: totales,
                  explicacion: _explicacion,
                  alReintentar: () => setState(() {
                    _explicacion = _pedirExplicacion();
                  }),
                  elegida: situacion,
                  // Tocar otra vez la misma quita el filtro.
                  alElegir: (tocada) => _filtrar(situacion: tocada == situacion ? null : tocada),
                ),
              ),
              if (procesa && totales.porRevisar + totales.malEscritos > 0) ...[
                const SizedBox(height: 16),
                Wrap(
                  spacing: 12,
                  runSpacing: 12,
                  children: [
                    if (totales.porRevisar > 0)
                      FilledButton(
                        onPressed: () => context.go(seleccion.ruta(campanaId, 'revision')),
                        child: Text('Revisar ${contar(totales.porRevisar, 'pendiente', 'pendientes')}'),
                      ),
                    if (totales.malEscritos > 0)
                      OutlinedButton(
                        onPressed: () =>
                            context.go(seleccion.ruta(campanaId, 'revision', situacion: Situacion.malEscrita)),
                        child: Text(
                          'Corregir ${contar(totales.malEscritos, 'cédula mal escrita', 'cédulas mal escritas')}',
                        ),
                      ),
                  ],
                ),
              ],
              if (widget.porReevaluar.where((p) => seleccion.incluye(estructura, p.liderId)).toList() case final suyos
                  when suyos.isNotEmpty) ...[
                const SizedBox(height: 24),
                ConstrainedBox(
                  constraints: const BoxConstraints(maxWidth: 760),
                  child: AvisoPorReevaluar(
                    suyos,
                    elegido: seleccion.liderId,
                    alElegir: (id) => alElegir(Seleccion.lider(id, vista: Vista.individual)),
                  ),
                ),
              ],
              if (totales.entregados > 0) ...[
                const SizedBox(height: 32),
                ConstrainedBox(
                  constraints: const BoxConstraints(maxWidth: 760),
                  child: PanelMedicion(
                    medicion: _medicion,
                    alReintentar: _medirOtraVez,
                    elegida: zona,
                    // Tocar otra vez la misma quita el filtro.
                    alElegir: (tocada) => _filtrar(zona: tocada == zona ? null : tocada),
                  ),
                ),
                const SizedBox(height: 32),
                Wrap(
                  key: _tituloDelListado,
                  crossAxisAlignment: WrapCrossAlignment.center,
                  spacing: 12,
                  runSpacing: 8,
                  children: [
                    Text('Registros entregados', style: Theme.of(context).textTheme.titleMedium),
                    if (situacion == null && zona == null)
                      Text(
                        'Toca un color de la cuenta o un lugar para ver solo esos.',
                        style: Theme.of(context).textTheme.bodySmall,
                      )
                    else ...[
                      if (zona != null) Text('Votan en ${zona.nombre}') else EtiquetaSituacion(situacion!),
                      TextButton(onPressed: _filtrar, child: const Text('Ver todos')),
                    ],
                  ],
                ),
                const SizedBox(height: 8),
              ],
              if (zona != null)
                Esperar(
                  dato: _medicion,
                  alReintentar: _medirOtraVez,
                  construir: (_, medicion) {
                    final registros = medicion.puestos
                        .where(zona.contiene)
                        .fold(0, (suma, puesto) => suma + puesto.registros);
                    return registros == 0 ? const Text('Nadie de este listado vota ahí.') : listado(registros);
                  },
                )
              else if (situacion != null && totales.entregados > 0 && totales.de(situacion) == 0)
                const Text('No hay registros en esta situación.')
              else
                listado(situacion == null ? totales.entregados : totales.de(situacion)),
            ],
          ),
        ),
      ),
    );
  }
}

/// El nombre de lo elegido y dónde está dentro de la campaña.
class _Titulo extends StatelessWidget {
  const _Titulo({required this.campana, required this.estructura, required this.seleccion, required this.alElegir});

  final Campana campana;
  final Estructura estructura;
  final Seleccion seleccion;
  final ValueChanged<Seleccion> alElegir;

  @override
  Widget build(BuildContext context) {
    final textos = Theme.of(context).textTheme;
    final lider = estructura.porId[seleccion.liderId];
    final encima = lider == null ? const <Lider>[] : estructura.encimaDe(lider);
    final grupo = estructura.grupo(seleccion.grupoId ?? (encima.firstOrNull ?? lider)?.grupoId ?? '');
    final (nombre, detalle) = switch ((lider, grupo)) {
      (final lider?, _) => (
        lider.nombre,
        [encima.isEmpty ? 'Líder' : 'Sublíder de ${encima.last.nombre}', ?lider.codigo].join(', '),
      ),
      (_, final grupo?) => (
        grupo.nombre,
        'Grupo con ${contar(grupo.lideres.length, 'líder', 'líderes')} y '
            '${contar(grupo.sublideres, 'sublíder', 'sublíderes')}',
      ),
      _ => ('Toda la campaña', contar(estructura.porId.length, 'líder o sublíder', 'líderes y sublíderes')),
    };
    final camino = [
      if (lider != null && grupo != null) (grupo.nombre, Seleccion.grupo(grupo.id)),
      for (final l in encima) (l.nombre, Seleccion.lider(l.id)),
    ];
    return Column(
      crossAxisAlignment: CrossAxisAlignment.start,
      children: [
        if (camino.isNotEmpty)
          Wrap(
            crossAxisAlignment: WrapCrossAlignment.center,
            children: [
              for (final (texto, destino) in camino) ...[
                TextButton(
                  style: TextButton.styleFrom(padding: EdgeInsets.zero, minimumSize: const Size(0, 40)),
                  onPressed: () => alElegir(destino),
                  child: Text(texto),
                ),
                const Icon(Icons.chevron_right, size: 16, color: Colores.tintaSuave),
              ],
            ],
          ),
        Semantics(header: true, child: Text(nombre, style: textos.headlineSmall)),
        Text(detalle, style: textos.bodySmall),
        if (seleccion.esCampana)
          Text(
            campana.territorio?.enPalabras ??
                'Falta decir a qué cargo aspira y dónde: sin eso no se puede validar en la Registraduría.',
            style: textos.bodySmall,
          ),
      ],
    );
  }
}

class _CambioDeVista extends StatelessWidget {
  const _CambioDeVista({required this.lider, required this.vista, required this.alElegir});

  final Lider lider;
  final Vista vista;
  final ValueChanged<Seleccion> alElegir;

  @override
  Widget build(BuildContext context) => Wrap(
    crossAxisAlignment: WrapCrossAlignment.center,
    spacing: 16,
    runSpacing: 8,
    children: [
      SegmentedButton<Vista>(
        showSelectedIcon: false,
        segments: const [
          ButtonSegment(value: Vista.individual, label: Text('Individual')),
          ButtonSegment(value: Vista.grupal, label: Text('Grupal')),
        ],
        selected: {vista},
        onSelectionChanged: (elegidas) => alElegir(Seleccion.lider(lider.id, vista: elegidas.single)),
      ),
      Text(
        vista == Vista.individual
            ? 'Solo lo que entregó ${lider.nombre}.'
            : 'Lo de ${lider.nombre} y ${lider.personasDebajo == 1 ? 'su sublíder' : 'sus ${cifra(lider.personasDebajo)} sublíderes'}.',
        style: Theme.of(context).textTheme.bodySmall,
      ),
    ],
  );
}
