import 'package:material_ui/material_ui.dart';

import '../comun/formatos.dart';
import '../comun/situaciones.dart';
import '../datos/modelos.dart';
import '../tema.dart';

/// Los totales de lo que se eligió. Muestra la cuenta completa, de lo entregado a lo que cuenta, y dice el
/// motivo de cada resta: ningún registro desaparece sin explicación.
class Resumen extends StatelessWidget {
  const Resumen({required this.totales, super.key});

  final Totales totales;

  @override
  Widget build(BuildContext context) {
    final textos = Theme.of(context).textTheme;
    if (totales.entregados == 0) {
      return Padding(
        padding: const EdgeInsets.symmetric(vertical: 24),
        child: Text('Todavía no hay registros entregados.', style: textos.bodyMedium),
      );
    }
    return Column(
      crossAxisAlignment: CrossAxisAlignment.start,
      children: [
        Wrap(
          crossAxisAlignment: WrapCrossAlignment.end,
          spacing: 14,
          runSpacing: 6,
          children: [
            Text(cifra(totales.cuentan), style: textos.displaySmall),
            Padding(
              padding: const EdgeInsets.only(bottom: 3),
              child: Text(
                '${totales.cuentan == 1 ? 'cuenta' : 'cuentan'} de '
                '${contar(totales.entregados, 'entregado', 'entregados')} '
                '(${porcentaje(totales.porcentaje(totales.cuentan))})',
                style: textos.titleMedium,
              ),
            ),
          ],
        ),
        const SizedBox(height: 16),
        _Barra(totales: totales),
        const SizedBox(height: 16),
        _Total(nombre: 'Entregados', cantidad: totales.entregados, totales: totales),
        for (final situacion in situacionesQueNoCuentan) _Parte(situacion: situacion, totales: totales, resta: true),
        const Divider(height: 13),
        _Total(nombre: 'Cuentan', cantidad: totales.cuentan, totales: totales),
        for (final situacion in situacionesQueCuentan) _Parte(situacion: situacion, totales: totales),
        const SizedBox(height: 8),
        Text(
          'Todavía no hay verdes: un registro pasa a verde cuando la Registraduría lo valide.',
          style: textos.bodySmall,
        ),
      ],
    );
  }
}

/// Todo lo entregado partido por situación. El ancho de cada tramo es su parte del total.
class _Barra extends StatelessWidget {
  const _Barra({required this.totales});

  final Totales totales;

  @override
  Widget build(BuildContext context) => ExcludeSemantics(
    // Quien usa un lector de pantalla recibe lo mismo, con números, en los renglones de abajo.
    child: SizedBox(
      height: 20,
      child: Row(
        spacing: 2,
        children: [
          for (final situacion in [...situacionesQueCuentan, ...situacionesQueNoCuentan])
            if (totales.de(situacion) > 0)
              Expanded(
                flex: totales.de(situacion),
                child: Tooltip(
                  message:
                      '${Apariencia.de(situacion).nombre}: ${cifra(totales.de(situacion))} '
                      '(${porcentaje(totales.porcentaje(totales.de(situacion)))})',
                  child: DecoratedBox(
                    decoration: BoxDecoration(
                      color: Apariencia.de(situacion).color,
                      borderRadius: BorderRadius.circular(4),
                    ),
                    child: const SizedBox.expand(),
                  ),
                ),
              ),
        ],
      ),
    ),
  );
}

class _Total extends StatelessWidget {
  const _Total({required this.nombre, required this.cantidad, required this.totales});

  final String nombre;
  final int cantidad;
  final Totales totales;

  @override
  Widget build(BuildContext context) => _Renglon(
    texto: Text(nombre, style: Theme.of(context).textTheme.titleMedium),
    cantidad: cifra(cantidad),
    porcentaje: porcentaje(totales.porcentaje(cantidad)),
  );
}

class _Parte extends StatelessWidget {
  const _Parte({required this.situacion, required this.totales, this.resta = false});

  final Situacion situacion;
  final Totales totales;
  final bool resta;

  @override
  Widget build(BuildContext context) {
    final textos = Theme.of(context).textTheme;
    final apariencia = Apariencia.de(situacion);
    final cantidad = totales.de(situacion);
    return _Renglon(
      marca: apariencia.color,
      texto: Text.rich(
        TextSpan(
          children: [
            TextSpan(text: '${apariencia.nombre}. ', style: textos.titleSmall),
            TextSpan(text: apariencia.explicacion, style: textos.bodySmall),
          ],
        ),
      ),
      cantidad: resta && cantidad > 0 ? '−${cifra(cantidad)}' : cifra(cantidad),
      porcentaje: porcentaje(totales.porcentaje(cantidad)),
    );
  }
}

class _Renglon extends StatelessWidget {
  const _Renglon({required this.texto, required this.cantidad, required this.porcentaje, this.marca});

  final Color? marca;
  final Widget texto;
  final String cantidad;
  final String porcentaje;

  @override
  Widget build(BuildContext context) {
    final textos = Theme.of(context).textTheme;
    return MergeSemantics(
      child: Padding(
        padding: const EdgeInsets.symmetric(vertical: 5),
        child: Row(
          crossAxisAlignment: CrossAxisAlignment.start,
          children: [
            if (marca != null)
              Padding(
                padding: const EdgeInsets.only(left: 12, top: 4, right: 10),
                child: DecoratedBox(
                  decoration: BoxDecoration(color: marca, borderRadius: BorderRadius.circular(3)),
                  child: const SizedBox.square(dimension: 12),
                ),
              ),
            Expanded(child: texto),
            const SizedBox(width: 12),
            SizedBox(
              width: 60,
              child: Text(
                cantidad,
                textAlign: TextAlign.end,
                style: textos.titleSmall?.copyWith(fontFeatures: cifrasAlineadas),
              ),
            ),
            SizedBox(
              width: 68,
              child: Text(
                porcentaje,
                textAlign: TextAlign.end,
                style: textos.bodySmall?.copyWith(fontFeatures: cifrasAlineadas),
              ),
            ),
          ],
        ),
      ),
    );
  }
}
