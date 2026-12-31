import 'package:http/http.dart' as http;
import 'package:intl/date_symbol_data_local.dart';
import 'package:intl/intl.dart';
import 'package:material_ui/material_ui.dart';

import 'comun/estados.dart';
import 'datos/api.dart';
import 'presentacion/presentacion.dart';
import 'rutas.dart';
import 'sesion/marca_de_pruebas.dart' if (dart.library.js_interop) 'sesion/marca_web.dart';
import 'sesion/sesion.dart';
import 'tema.dart';

Future<void> main() async {
  Intl.defaultLocale = 'es_CO';
  await initializeDateFormatting('es_CO');
  // La API está en la misma dirección de la página. En desarrollo la conecta web_dev_config.yaml.
  runApp(
    PlataformaWeb(
      api: Api(cliente: http.Client(), base: Uri.base, marca: leerMarca),
    ),
  );
}

class PlataformaWeb extends StatefulWidget {
  const PlataformaWeb({required this.api, this.rutaInicial = '/', super.key});

  final Api api;
  final String rutaInicial;

  @override
  State<PlataformaWeb> createState() => _PlataformaWebState();
}

class _PlataformaWebState extends State<PlataformaWeb> {
  final _presentacion = Presentacion();
  late final _sesion = Sesion(widget.api);
  late final _rutas = crearRutas(widget.api, widget.rutaInicial, _sesion, _presentacion);

  @override
  void dispose() {
    _rutas.dispose();
    _sesion.dispose();
    _presentacion.dispose();
    super.dispose();
  }

  @override
  Widget build(BuildContext context) => ConPresentacion(
    presentacion: _presentacion,
    child: ConSesion(
      sesion: _sesion,
      child: MaterialApp.router(
        title: 'Plataforma Electoral',
        debugShowCheckedModeBanner: false,
        theme: temaClaro(),
        routerConfig: _rutas,
        locale: const Locale('es', 'CO'),
        supportedLocales: const [Locale('es', 'CO')],
        localizationsDelegates: GlobalMaterialLocalizations.delegates,
        // Mientras no se sepa quién es, no se abre ninguna pantalla.
        builder: (context, pantalla) {
          final sesion = Sesion.de(context);
          if (sesion.lista) return pantalla!;
          return Material(
            child: sesion.error == null ? const Cargando() : Aviso.error(sesion.error!, alReintentar: sesion.consultar),
          );
        },
      ),
    ),
  );
}
