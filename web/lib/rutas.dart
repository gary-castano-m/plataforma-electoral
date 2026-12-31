import 'package:go_router/go_router.dart';
import 'package:material_ui/material_ui.dart';

import 'campanas/pantalla_campanas.dart';
import 'datos/api.dart';
import 'datos/modelos.dart';
import 'documentos/pantalla_documentos.dart';
import 'presentacion/presentacion.dart';
import 'resultados/pantalla_resultados.dart';
import 'resultados/seleccion.dart';
import 'revision/pantalla_revision.dart';
import 'sesion/pantalla_clave.dart';
import 'sesion/pantalla_entrar.dart';
import 'sesion/sesion.dart';
import 'usuarios/pantalla_usuarios.dart';

/// Cada pantalla tiene su dirección, y lo que se está mirando también va en ella. Por eso funcionan el botón
/// de atrás del navegador, recargar la página y guardar un enlace.
GoRouter crearRutas(Api api, String inicial, Sesion sesion, Presentacion presentacion) => GoRouter(
  initialLocation: inicial,
  refreshListenable: Listenable.merge([sesion, presentacion]),
  redirect: (_, estado) {
    final entrando = sesion.usuario == null || sesion.usuario!.debeCambiarClave;
    return sesion.desviar(estado.uri) ?? (entrando ? null : presentacion.desviar(estado.uri));
  },
  routes: [
    GoRoute(path: '/entrar', builder: (_, _) => const PantallaEntrar()),
    GoRoute(path: '/clave', builder: (_, _) => const PantallaClave()),
    GoRoute(
      path: '/usuarios',
      builder: (_, _) => PantallaUsuarios(api: api),
    ),
    GoRoute(
      path: '/',
      builder: (_, _) => PantallaCampanas(api: api),
    ),
    GoRoute(
      path: '/campanas/:campanaId/resultados',
      builder: (_, estado) => PantallaResultados(
        key: ValueKey(estado.pathParameters['campanaId']),
        api: api,
        campanaId: estado.pathParameters['campanaId']!,
        seleccion: Seleccion.deParametros(estado.uri.queryParameters),
        situacion: Situacion.deParametro(estado.uri.queryParameters['situacion']),
        zona: Zona.deParametros(estado.uri.queryParameters),
      ),
    ),
    GoRoute(
      path: '/campanas/:campanaId/revision',
      builder: (_, estado) => PantallaRevision(
        key: ValueKey(estado.pathParameters['campanaId']),
        api: api,
        campanaId: estado.pathParameters['campanaId']!,
        seleccion: Seleccion.deParametros(estado.uri.queryParameters),
        malEscritas: Situacion.deParametro(estado.uri.queryParameters['situacion']) == Situacion.malEscrita,
      ),
    ),
    GoRoute(
      path: '/campanas/:campanaId/documentos',
      builder: (_, estado) => PantallaDocumentos(
        key: ValueKey(estado.pathParameters['campanaId']),
        api: api,
        campanaId: estado.pathParameters['campanaId']!,
        seleccion: Seleccion.deParametros(estado.uri.queryParameters),
      ),
    ),
  ],
  errorBuilder: (context, _) => Scaffold(
    body: Center(
      child: Column(
        mainAxisSize: MainAxisSize.min,
        spacing: 16,
        children: [
          const Text('Esta dirección no existe.'),
          FilledButton(onPressed: () => context.go('/'), child: const Text('Ver las campañas')),
        ],
      ),
    ),
  ),
);
