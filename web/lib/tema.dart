import 'package:material_ui/material_ui.dart';

/// Los colores de la interfaz. Son neutros a propósito: el color queda reservado para la situación de cada
/// registro (ver comun/situaciones.dart), que es lo que hay que distinguir de un vistazo.
abstract final class Colores {
  static const tinta = Color(0xFF1B2430);
  static const tintaSuave = Color(0xFF55606E);
  static const linea = Color(0xFFDCE1E7);
  static const fondo = Color(0xFFF3F5F8);
  static const papel = Color(0xFFFFFFFF);
  static const acento = Color(0xFF1F4E79);
  static const acentoSuave = Color(0xFFE3ECF5);

  /// Solo para las alertas entre campañas. Es más oscuro que el rojo de un registro repetido.
  static const alerta = Color(0xFFA3160F);
}

/// Dígitos del mismo ancho, para que las cifras de una columna queden alineadas.
const cifrasAlineadas = [FontFeature.tabularFigures()];

/// El color de una campaña, por ejemplo el de su partido, puesto donde no confunda. Va en la barra de arriba, en los
/// botones y en los enlaces; nunca en la situación de un registro ni en las alertas.
class ColorDeCampana {
  const ColorDeCampana(this.fondo);

  /// `null` si la campaña no tiene, y entonces todo queda neutro.
  static ColorDeCampana? de(String? hexadecimal) =>
      hexadecimal == null ? null : ColorDeCampana(Color(0xFF000000 | int.parse(hexadecimal.substring(1), radix: 16)));

  final Color fondo;

  /// Blanco o negro, el que se lea bien encima. Uno de los dos siempre llega a [_contrasteMinimo].
  Color get encima => contraste(fondo, Colores.papel) >= _contrasteMinimo ? Colores.papel : Colors.black;

  /// El mismo color, oscurecido lo necesario para leerse como texto sobre las superficies claras. Un amarillo de
  /// partido como letra sobre blanco no se vería.
  Color get comoTexto {
    var color = fondo;
    while (contraste(color, Colores.fondo) < _contrasteMinimo) {
      color = Color.lerp(color, Colors.black, .08)!;
    }
    return color;
  }

  /// El que piden las pautas de accesibilidad (WCAG AA) para un texto normal.
  static const _contrasteMinimo = 4.5;

  static double contraste(Color a, Color b) {
    final (uno, otro) = (a.computeLuminance() + .05, b.computeLuminance() + .05);
    return uno > otro ? uno / otro : otro / uno;
  }
}

ThemeData temaClaro([ColorDeCampana? campana]) {
  final acento = campana?.comoTexto ?? Colores.acento;
  final colores = ColorScheme.fromSeed(seedColor: Colores.acento).copyWith(
    primary: acento,
    onPrimary: Colores.papel,
    secondaryContainer: Colores.acentoSuave,
    onSecondaryContainer: Colores.acento,
    surface: Colores.papel,
    onSurface: Colores.tinta,
    onSurfaceVariant: Colores.tintaSuave,
    outline: const Color(0xFF8A94A1),
    outlineVariant: Colores.linea,
  );
  const esquinas = RoundedRectangleBorder(borderRadius: BorderRadius.all(Radius.circular(8)));
  return ThemeData(
    colorScheme: colores,
    fontFamily: 'PublicSans',
    scaffoldBackgroundColor: Colores.fondo,
    dividerTheme: const DividerThemeData(color: Colores.linea, space: 1, thickness: 1),
    textTheme: const TextTheme(
      displaySmall: TextStyle(fontSize: 48, height: 1, fontWeight: FontWeight.w700, letterSpacing: -1),
      headlineSmall: TextStyle(fontSize: 24, height: 1.25, fontWeight: FontWeight.w700, letterSpacing: -.3),
      titleMedium: TextStyle(fontSize: 16, height: 1.35, letterSpacing: 0, fontWeight: FontWeight.w600),
      titleSmall: TextStyle(fontSize: 14, height: 1.4, letterSpacing: 0, fontWeight: FontWeight.w600),
      bodyLarge: TextStyle(fontSize: 15, height: 1.45, letterSpacing: 0),
      bodyMedium: TextStyle(fontSize: 14, height: 1.45, letterSpacing: 0),
      bodySmall: TextStyle(fontSize: 13, height: 1.4, letterSpacing: 0, color: Colores.tintaSuave),
    ).apply(bodyColor: Colores.tinta, displayColor: Colores.tinta),
    filledButtonTheme: const FilledButtonThemeData(style: ButtonStyle(shape: WidgetStatePropertyAll(esquinas))),
    outlinedButtonTheme: const OutlinedButtonThemeData(style: ButtonStyle(shape: WidgetStatePropertyAll(esquinas))),
    inputDecorationTheme: const InputDecorationThemeData(
      border: OutlineInputBorder(borderRadius: BorderRadius.all(Radius.circular(8))),
    ),
    snackBarTheme: const SnackBarThemeData(behavior: SnackBarBehavior.floating, width: 560),
  );
}
