import 'package:material_ui/material_ui.dart';
import 'package:web/web.dart' as web;

/// El navegador ya sabe mostrar un PDF, con su zoom y sus páginas. Se le deja ese trabajo.
Widget visor(Uri direccion) => HtmlElementView.fromTagName(
  tagName: 'iframe',
  onElementCreated: (elemento) => (elemento as web.HTMLIFrameElement)
    ..title = 'La hoja'
    ..style.border = '0'
    ..src = '$direccion',
);
