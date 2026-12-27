import 'package:material_ui/material_ui.dart';

import '../datos/modelos.dart';

/// Cómo se ve y cómo se explica cada situación. El color nunca va solo: siempre lo acompañan un ícono y un
/// texto, para quien no distingue bien los colores y para cuando se imprime en blanco y negro.
class Apariencia {
  const Apariencia({
    required this.nombre,
    required this.color,
    required this.fondo,
    required this.icono,
    required this.explicacion,
  });

  factory Apariencia.de(Situacion situacion) => switch (situacion) {
    Situacion.validado => const Apariencia(
      nombre: 'Validado',
      color: Color(0xFF12A150),
      fondo: Color(0xFFE0F2E7),
      icono: Icons.check_circle_outline,
      explicacion: 'No se repiten y la Registraduría confirma que votan en el territorio de la campaña.',
    ),
    Situacion.sinValidar => const Apariencia(
      nombre: 'Sin validar',
      color: Color(0xFF7D8794),
      fondo: Color(0xFFEDEFF2),
      icono: Icons.schedule,
      explicacion: 'No están en ningún otro listado. Falta consultarlos en la Registraduría.',
    ),
    Situacion.repetidoPrimero => const Apariencia(
      nombre: 'Repetido, llegó primero',
      color: Color(0xFFE0A100),
      fondo: Color(0xFFFFF3CC),
      icono: Icons.warning_amber_rounded,
      explicacion: 'Otro líder también los entregó, pero después.',
    ),
    Situacion.repetidoDespues => const Apariencia(
      nombre: 'Repetido, llegó después',
      color: Color(0xFFC8372D),
      fondo: Color(0xFFFCE4E1),
      icono: Icons.block,
      explicacion: 'Otro líder los había entregado antes, y cuentan en su listado.',
    ),
    Situacion.duplicadoPropio => const Apariencia(
      nombre: 'Duplicado del mismo líder',
      color: Color(0xFF5B6FB5),
      fondo: Color(0xFFE6EAF6),
      icono: Icons.copy_all_outlined,
      explicacion: 'Ya venían en otra entrega suya, por ejemplo en una hoja repetida.',
    ),
    Situacion.porRevisar => const Apariencia(
      nombre: 'Por revisar',
      color: Color(0xFFB4BCC6),
      fondo: Color(0xFFEDEFF2),
      icono: Icons.visibility_outlined,
      explicacion: 'Una persona tiene que confirmar lo que se leyó.',
    ),
    Situacion.malEscrita => const Apariencia(
      nombre: 'Cédula mal escrita',
      color: Color(0xFFA0499A),
      fondo: Color(0xFFF5E6F4),
      icono: Icons.edit_off_outlined,
      explicacion: 'El número que está en la hoja no puede ser una cédula. Cuentan si se corrigen.',
    ),
    Situacion.fueraDelCenso => const Apariencia(
      nombre: 'Fuera del censo',
      color: Color(0xFF1C8FA8),
      fondo: Color(0xFFDFF2F6),
      icono: Icons.person_search_outlined,
      explicacion: 'La Registraduría no encontró esa cédula.',
    ),
    Situacion.fueraDelTerritorio => const Apariencia(
      nombre: 'Vota en otra parte',
      color: Color(0xFF9A6234),
      fondo: Color(0xFFF4E9DD),
      icono: Icons.wrong_location_outlined,
      explicacion: 'Están en el censo, pero votan donde el candidato no aspira.',
    ),
    Situacion.descartado => const Apariencia(
      nombre: 'Descartado',
      color: Color(0xFF3E4651),
      fondo: Color(0xFFE2E5E9),
      icono: Icons.delete_outline,
      explicacion: 'Alguien los revisó y decidió que no sirven.',
    ),
    Situacion.desconocida => const Apariencia(
      nombre: 'Otra situación',
      color: Color(0xFF7D8794),
      fondo: Color(0xFFEDEFF2),
      icono: Icons.help_outline,
      explicacion: '',
    ),
  };

  final String nombre;
  final Color color;
  final Color fondo;
  final IconData icono;
  final String explicacion;
}

/// Las que suman a la campaña, en el orden en que se muestran.
const situacionesQueCuentan = [Situacion.validado, Situacion.sinValidar, Situacion.repetidoPrimero];

/// Las que se restan de lo entregado.
const situacionesQueNoCuentan = [
  Situacion.repetidoDespues,
  Situacion.duplicadoPropio,
  Situacion.porRevisar,
  Situacion.malEscrita,
  Situacion.fueraDelCenso,
  Situacion.fueraDelTerritorio,
  Situacion.descartado,
];

/// Las que salen de consultar a la Registraduría. Mientras no haya ninguna, su renglón en cero solo haría ruido.
const situacionesDeLaConsulta = [Situacion.validado, Situacion.fueraDelCenso, Situacion.fueraDelTerritorio];

class EtiquetaSituacion extends StatelessWidget {
  const EtiquetaSituacion(this.situacion, {super.key});

  final Situacion situacion;

  @override
  Widget build(BuildContext context) {
    final apariencia = Apariencia.de(situacion);
    return DecoratedBox(
      decoration: BoxDecoration(color: apariencia.fondo, borderRadius: BorderRadius.circular(6)),
      child: Padding(
        padding: const EdgeInsets.fromLTRB(6, 3, 8, 3),
        child: Row(
          mainAxisSize: MainAxisSize.min,
          spacing: 6,
          children: [
            Icon(apariencia.icono, size: 16, color: Color.lerp(apariencia.color, Colors.black, .35)),
            Flexible(
              child: Text(
                apariencia.nombre,
                style: const TextStyle(fontSize: 13, height: 1.35, fontWeight: FontWeight.w600),
              ),
            ),
          ],
        ),
      ),
    );
  }
}
