import 'package:go_router/go_router.dart';
import 'package:material_ui/material_ui.dart';

import '../alertas/boton_de_alertas.dart';
import '../datos/api.dart';
import '../datos/modelos.dart';
import '../presentacion/presentacion.dart';
import '../resultados/seleccion.dart';
import '../sesion/menu_de_usuario.dart';
import '../sesion/sesion.dart';
import '../tema.dart';
import 'formatos.dart';

enum Seccion { resultados, revision, documentos }

/// A partir de este ancho caben las listas al lado del detalle. Con menos, se ve una cosa a la vez.
const anchoDeDosPaneles = 960.0;

/// La barra de arriba, igual en todas las pantallas de una campaña.
class Marco extends StatelessWidget {
  const Marco({
    required this.api,
    required this.version,
    required this.campana,
    required this.seccion,
    required this.seleccion,
    required this.porRevisar,
    required this.alActualizar,
    required this.cuerpo,
    super.key,
  });

  final Api api;

  /// Sube cuando cambia algo de la campaña.
  final int version;
  final Campana campana;
  final Seccion seccion;

  /// Se conserva al cambiar de sección: si miras a Marta, revisas lo de Marta.
  final Seleccion seleccion;
  final int porRevisar;
  final VoidCallback alActualizar;
  final Widget cuerpo;

  @override
  Widget build(BuildContext context) {
    final presentando = Presentacion.de(context).campanaId != null;
    final sesion = Sesion.de(context);
    final color = ColorDeCampana.de(campana.color);
    final fondo = color?.fondo ?? Colores.papel;
    final angosto = MediaQuery.sizeOf(context).width < 720;
    // Quien solo puede ver los resultados no necesita pestañas.
    final conSecciones = sesion.puede(Permiso.recibir);
    final secciones = Wrap(
      spacing: 4,
      children: [
        _Pestana(
          texto: 'Resultados',
          color: color,
          activa: seccion == Seccion.resultados,
          alTocar: () => context.go(seleccion.ruta(campana.id, 'resultados')),
        ),
        if (sesion.puede(Permiso.procesar))
          _Pestana(
            texto: 'Por revisar',
            cantidad: porRevisar,
            color: color,
            activa: seccion == Seccion.revision,
            alTocar: () => context.go(seleccion.ruta(campana.id, 'revision')),
          ),
        _Pestana(
          texto: 'Documentos',
          color: color,
          activa: seccion == Seccion.documentos,
          alTocar: () => context.go(seleccion.ruta(campana.id, 'documentos')),
        ),
      ],
    );
    return Scaffold(
      body: SafeArea(
        child: Column(
          children: [
            Material(
              color: fondo,
              child: Padding(
                padding: const EdgeInsets.symmetric(horizontal: 12, vertical: 8),
                child: IconButtonTheme(
                  data: IconButtonThemeData(style: IconButton.styleFrom(foregroundColor: color?.encima)),
                  child: Row(
                    children: [
                      if (!presentando && !sesion.deUnaSolaCampana)
                        IconButton(
                          tooltip: 'Cambiar de campaña',
                          onPressed: () => context.go('/'),
                          icon: const Icon(Icons.grid_view_outlined),
                        ),
                      const SizedBox(width: 4),
                      Expanded(
                        child: Text(
                          campana.nombre,
                          overflow: TextOverflow.ellipsis,
                          style: Theme.of(context).textTheme.titleMedium?.copyWith(color: color?.encima),
                        ),
                      ),
                      if (!presentando && sesion.puede(Permiso.administrar))
                        Padding(
                          padding: const EdgeInsets.symmetric(horizontal: 8),
                          child: BotonDeAlertas(api: api, version: version),
                        ),
                      if (!angosto && conSecciones) secciones,
                      if (sesion.puede(Permiso.procesar)) BotonDePresentacion(campanaId: campana.id),
                      IconButton(tooltip: 'Actualizar', onPressed: alActualizar, icon: const Icon(Icons.refresh)),
                      if (!presentando) const MenuDeUsuario(),
                    ],
                  ),
                ),
              ),
            ),
            if (angosto && conSecciones)
              Material(
                color: fondo,
                child: Padding(
                  padding: const EdgeInsets.fromLTRB(12, 0, 12, 8),
                  child: Align(alignment: Alignment.centerLeft, child: secciones),
                ),
              ),
            const Divider(),
            if (!campana.recibeCambios)
              ColoredBox(
                color: const Color(0xFFFFF3CC),
                child: SizedBox(
                  width: double.infinity,
                  child: Padding(
                    padding: const EdgeInsets.symmetric(horizontal: 24, vertical: 10),
                    child: Text(
                      'Esta campaña está ${campana.estado.name}: se puede consultar, pero no recibe cambios.',
                    ),
                  ),
                ),
              ),
            Expanded(child: cuerpo),
          ],
        ),
      ),
    );
  }
}

class _Pestana extends StatelessWidget {
  const _Pestana({required this.texto, required this.activa, required this.alTocar, this.color, this.cantidad = 0});

  final String texto;
  final bool activa;

  /// El de la barra donde está, si no es neutra.
  final ColorDeCampana? color;
  final int cantidad;
  final VoidCallback alTocar;

  @override
  Widget build(BuildContext context) => Semantics(
    selected: activa,
    child: TextButton(
      onPressed: alTocar,
      style: TextButton.styleFrom(
        backgroundColor: !activa
            ? null
            : color == null
            ? Colores.acentoSuave
            : Colores.papel,
        foregroundColor: activa ? color?.comoTexto ?? Colores.acento : color?.encima ?? Colores.tintaSuave,
        shape: RoundedRectangleBorder(borderRadius: BorderRadius.circular(8)),
        padding: const EdgeInsets.symmetric(horizontal: 14, vertical: 14),
      ),
      child: Text(cantidad == 0 ? texto : '$texto (${cifra(cantidad)})'),
    ),
  );
}
