import 'package:go_router/go_router.dart';
import 'package:material_ui/material_ui.dart';

import '../comun/datos_campana.dart';
import '../comun/estados.dart';
import '../comun/formatos.dart';
import '../comun/marco.dart';
import '../datos/api.dart';
import '../datos/modelos.dart';
import '../tema.dart';
import 'arbol.dart';
import 'listado.dart';
import 'resumen.dart';
import 'seleccion.dart';

/// Los resultados de la campaña: a la izquierda se elige de quién, a la derecha se ve.
class PantallaResultados extends StatelessWidget {
  const PantallaResultados({required this.api, required this.campanaId, required this.seleccion, super.key});

  final Api api;
  final String campanaId;
  final Seleccion seleccion;

  @override
  Widget build(BuildContext context) => DatosCampana(
    api: api,
    campanaId: campanaId,
    construir: (campana, estructura, version, actualizar) {
      void elegir(Seleccion nueva) => context.go(nueva.ruta(campanaId, 'resultados'));

      final Widget cuerpo;
      if (estructura.porId.isEmpty) {
        cuerpo = const Aviso(
          icono: Icons.group_outlined,
          titulo: 'Esta campaña todavía no tiene líderes',
          detalle: 'Cuando se registre el primero, aquí se verán sus resultados.',
        );
      } else {
        final detalle = _Detalle(
          // Al cambiar de líder o actualizar empieza de cero: arriba y en la primera página.
          key: ValueKey((seleccion, version)),
          api: api,
          campanaId: campanaId,
          estructura: estructura,
          seleccion: seleccion,
          alElegir: elegir,
        );
        cuerpo = LayoutBuilder(
          builder: (context, medidas) {
            if (medidas.maxWidth < anchoDeDosPaneles) return detalle;
            return Row(
              crossAxisAlignment: CrossAxisAlignment.stretch,
              children: [
                SizedBox(
                  width: 320,
                  child: Material(
                    color: Colores.papel,
                    child: Arbol(estructura: estructura, seleccion: seleccion, alElegir: elegir),
                  ),
                ),
                const VerticalDivider(width: 1),
                Expanded(child: detalle),
              ],
            );
          },
        );
      }
      return Marco(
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

class _Detalle extends StatelessWidget {
  const _Detalle({
    required this.api,
    required this.campanaId,
    required this.estructura,
    required this.seleccion,
    required this.alElegir,
    super.key,
  });

  final Api api;
  final String campanaId;
  final Estructura estructura;
  final Seleccion seleccion;
  final ValueChanged<Seleccion> alElegir;

  Future<void> _elegirEnHoja(BuildContext context) async {
    final elegida = await showModalBottomSheet<Seleccion>(
      context: context,
      isScrollControlled: true,
      showDragHandle: true,
      builder: (hoja) => SizedBox(
        height: MediaQuery.sizeOf(hoja).height * .8,
        child: Arbol(estructura: estructura, seleccion: seleccion, alElegir: (nueva) => Navigator.pop(hoja, nueva)),
      ),
    );
    if (elegida != null) alElegir(elegida);
  }

  @override
  Widget build(BuildContext context) {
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
              _Titulo(estructura: estructura, seleccion: seleccion, alElegir: alElegir),
              if (lider != null && lider.tieneSublideres) ...[
                const SizedBox(height: 16),
                _CambioDeVista(lider: lider, vista: seleccion.vista, alElegir: alElegir),
              ],
              const SizedBox(height: 20),
              ConstrainedBox(
                constraints: const BoxConstraints(maxWidth: 760),
                child: Resumen(totales: totales),
              ),
              if (totales.porRevisar > 0) ...[
                const SizedBox(height: 16),
                Align(
                  alignment: Alignment.centerLeft,
                  child: FilledButton(
                    onPressed: () => context.go(seleccion.ruta(campanaId, 'revision')),
                    child: Text('Revisar ${contar(totales.porRevisar, 'pendiente', 'pendientes')}'),
                  ),
                ),
              ],
              if (totales.entregados > 0) ...[
                const SizedBox(height: 32),
                Text('Registros entregados', style: Theme.of(context).textTheme.titleMedium),
                const SizedBox(height: 8),
              ],
              Listado(
                api: api,
                campanaId: campanaId,
                filtro: seleccion.filtro(),
                total: totales.entregados,
                mostrarQuienEntrego: lider == null || (lider.tieneSublideres && seleccion.vista == Vista.grupal),
              ),
            ],
          ),
        ),
      ),
    );
  }
}

/// El nombre de lo elegido y dónde está dentro de la campaña.
class _Titulo extends StatelessWidget {
  const _Titulo({required this.estructura, required this.seleccion, required this.alElegir});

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
      (final lider?, _) => (lider.nombre, encima.isEmpty ? 'Líder' : 'Sublíder de ${encima.last.nombre}'),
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
