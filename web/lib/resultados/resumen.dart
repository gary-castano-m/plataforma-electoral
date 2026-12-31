import 'package:material_ui/material_ui.dart';

import '../comun/formatos.dart';
import '../comun/situaciones.dart';
import '../datos/modelos.dart';
import '../tema.dart';

/// Los totales de lo que se eligió. Arriba, el único porcentaje que hay que mirar; debajo y en cantidades, la cuenta
/// completa, de lo entregado a lo que cuenta, con el motivo de cada resta: ningún registro desaparece sin explicación.
class Resumen extends StatelessWidget {
  const Resumen({
    required this.totales,
    required this.explicacion,
    required this.alReintentar,
    required this.elegida,
    required this.alElegir,
    super.key,
  });

  final Totales totales;

  /// Los motivos de lo que no cuenta. Llegan después que los totales, porque el backend tarda más en armarlos.
  final Future<Explicacion> explicacion;
  final VoidCallback alReintentar;

  /// La que se está filtrando en el listado.
  final Situacion? elegida;
  final ValueChanged<Situacion> alElegir;

  @override
  Widget build(BuildContext context) => FutureBuilder(
    future: explicacion,
    builder: (context, foto) {
      final textos = Theme.of(context).textTheme;
      final repetidos = foto.data?.archivosRepetidos ?? const [];
      return Column(
        crossAxisAlignment: CrossAxisAlignment.start,
        children: [
          if (totales.entregados == 0)
            Text('Todavía no hay registros entregados.', style: textos.bodyMedium)
          else
            ..._cuenta(textos, foto),
          if (repetidos.isNotEmpty) ...[
            const SizedBox(height: 20),
            Text('Archivos que no se leyeron otra vez', style: textos.titleSmall),
            Text('Lo que traían no está sumado en los entregados.', style: textos.bodySmall),
            const SizedBox(height: 4),
            _Lineas(repetidos),
          ],
        ],
      );
    },
  );

  List<Widget> _cuenta(TextTheme textos, AsyncSnapshot<Explicacion> foto) => [
    _Aprovechamiento(totales),
    const SizedBox(height: 16),
    _Barra(totales: totales, alElegir: alElegir),
    const SizedBox(height: 16),
    _Total(nombre: 'Entregados', cantidad: totales.entregados),
    for (final situacion in situacionesQueNoCuentan.where(_seMuestra))
      _Parte(
        situacion: situacion,
        totales: totales,
        motivos: [...?foto.data?.restas.where((r) => r.situacion == situacion)],
        resta: true,
        elegida: situacion == elegida,
        alElegir: alElegir,
      ),
    if (foto.connectionState != ConnectionState.done)
      Padding(
        padding: const EdgeInsets.symmetric(vertical: 5),
        child: Text('Buscando el motivo de cada resta…', style: textos.bodySmall),
      )
    else if (foto.hasError)
      Wrap(
        crossAxisAlignment: WrapCrossAlignment.center,
        spacing: 8,
        children: [
          Text('No se pudo cargar el motivo de cada resta.', style: textos.bodySmall),
          TextButton(onPressed: alReintentar, child: const Text('Intentar otra vez')),
        ],
      ),
    const Divider(height: 13),
    _Total(
      // Sin decirlo, este número no cuadra con los que sirven de arriba.
      nombre: totales.porComprobar == 0 ? 'Cuentan' : 'Cuentan, con ${cifra(totales.porComprobar)} por comprobar',
      cantidad: totales.cuentan,
    ),
    for (final situacion in situacionesQueCuentan.where(_seMuestra))
      _Parte(situacion: situacion, totales: totales, elegida: situacion == elegida, alElegir: alElegir),
    if (totales.validados == 0) ...[
      const SizedBox(height: 8),
      Text(
        'Todavía no hay verdes: un registro pasa a verde cuando la Registraduría lo valide.',
        style: textos.bodySmall,
      ),
    ],
  ];

  /// Un motivo en cero no explica nada.
  bool _seMuestra(Situacion situacion) => totales.de(situacion) > 0;
}

/// De todo lo entregado, cuánto le sirve de verdad a esta campaña. Va en tinta y no en un color: el verde, el amarillo y
/// el rojo ya dicen qué pasó con cada registro.
class _Aprovechamiento extends StatelessWidget {
  const _Aprovechamiento(this.totales);

  final Totales totales;

  @override
  Widget build(BuildContext context) {
    final textos = Theme.of(context).textTheme;
    final parte = totales.aprovechamiento;
    return MergeSemantics(
      child: Container(
        width: double.infinity,
        padding: const EdgeInsets.fromLTRB(20, 16, 20, 18),
        decoration: BoxDecoration(color: Colores.tinta, borderRadius: BorderRadius.circular(10)),
        child: Column(
          crossAxisAlignment: CrossAxisAlignment.start,
          children: [
            Text(
              totales.esParcial ? 'Aprovechamiento real, por ahora' : 'Aprovechamiento real',
              style: textos.titleMedium?.copyWith(color: Colores.papel),
            ),
            const SizedBox(height: 8),
            Text(
              parte == null ? 'Aún no se sabe' : porcentaje(parte),
              style: (parte == null ? textos.headlineSmall : textos.displaySmall?.copyWith(fontSize: 60))?.copyWith(
                color: Colores.papel,
              ),
            ),
            const SizedBox(height: 8),
            Text(_enPalabras, style: textos.bodyLarge?.copyWith(color: Colores.papel)),
          ],
        ),
      ),
    );
  }

  String get _enPalabras {
    final sirven = totales.sirven;
    final faltan = totales.faltan;
    final entregados = cifra(totales.entregados);
    final hasta = porcentaje(totales.porcentaje(sirven + faltan));
    if (totales.aprovechamiento == null) {
      return 'De $entregados entregados, falta comprobar ${cifra(faltan)}. Puede llegar hasta $hasta.';
    }
    if (faltan > 0) {
      return '${cifra(sirven)} de $entregados entregados ya se sabe que le sirven a esta campaña. '
          '${contar(faltan, 'registro falta', 'registros faltan')} por comprobar: puede subir hasta $hasta.';
    }
    return '${cifra(sirven)} de $entregados entregados le ${sirven == 1 ? 'sirve' : 'sirven'} a esta campaña: '
        '${sirven == 1 ? 'puede' : 'pueden'} votar en su territorio.';
  }
}

/// Todo lo entregado partido por situación. El ancho de cada tramo es su parte del total.
class _Barra extends StatelessWidget {
  const _Barra({required this.totales, required this.alElegir});

  final Totales totales;
  final ValueChanged<Situacion> alElegir;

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
                  child: MouseRegion(
                    cursor: SystemMouseCursors.click,
                    child: GestureDetector(
                      onTap: () => alElegir(situacion),
                      child: DecoratedBox(
                        decoration: BoxDecoration(
                          color: Apariencia.de(situacion).color,
                          borderRadius: BorderRadius.circular(4),
                        ),
                        child: const SizedBox.expand(),
                      ),
                    ),
                  ),
                ),
              ),
        ],
      ),
    ),
  );
}

class _Total extends StatelessWidget {
  const _Total({required this.nombre, required this.cantidad});

  final String nombre;
  final int cantidad;

  @override
  Widget build(BuildContext context) => _Renglon(
    texto: Text(nombre, style: Theme.of(context).textTheme.titleMedium),
    cantidad: cifra(cantidad),
  );
}

class _Parte extends StatelessWidget {
  const _Parte({
    required this.situacion,
    required this.totales,
    required this.elegida,
    required this.alElegir,
    this.motivos = const [],
    this.resta = false,
  });

  final Situacion situacion;
  final Totales totales;
  final bool elegida;
  final ValueChanged<Situacion> alElegir;

  /// Vacía mientras no llegan: se muestra la explicación general.
  final List<Resta> motivos;
  final bool resta;

  @override
  Widget build(BuildContext context) {
    final textos = Theme.of(context).textTheme;
    final apariencia = Apariencia.de(situacion);
    final cantidad = totales.de(situacion);
    final explicacion = motivos.length == 1 ? motivos.single.explicacion : apariencia.explicacion;
    final renglon = _Renglon(
      marca: apariencia.color,
      texto: Text.rich(
        TextSpan(
          children: [
            TextSpan(text: '${apariencia.nombre}. ', style: textos.titleSmall),
            TextSpan(text: explicacion, style: textos.bodySmall),
          ],
        ),
      ),
      cantidad: resta ? '−${cifra(cantidad)}' : cifra(cantidad),
    );
    return Column(
      crossAxisAlignment: CrossAxisAlignment.stretch,
      children: [
        MergeSemantics(
          child: Semantics(
            button: true,
            selected: elegida,
            child: InkWell(
              onTap: () => alElegir(situacion),
              borderRadius: BorderRadius.circular(6),
              child: Ink(
                decoration: BoxDecoration(
                  color: elegida ? Colores.acentoSuave : null,
                  borderRadius: BorderRadius.circular(6),
                ),
                child: renglon,
              ),
            ),
          ),
        ),
        if (motivos.isNotEmpty)
          Padding(
            padding: const EdgeInsets.only(left: 34, bottom: 6),
            child: _Lineas([
              for (final motivo in motivos) ...[
                // Con un solo motivo, la cantidad y la explicación ya están en el renglón de arriba.
                if (motivos.length > 1) '${cifra(motivo.cantidad)}: ${motivo.explicacion}',
                ...motivo.detalle,
              ],
            ]),
          ),
      ],
    );
  }
}

/// Los detalles, uno por renglón. Si son muchos se ven los primeros y se pueden abrir los demás.
class _Lineas extends StatefulWidget {
  const _Lineas(this.lineas);

  final List<String> lineas;

  @override
  State<_Lineas> createState() => _LineasState();
}

class _LineasState extends State<_Lineas> {
  static const _aLaVista = 5;

  bool _todas = false;

  @override
  Widget build(BuildContext context) {
    final lineas = widget.lineas;
    return Column(
      crossAxisAlignment: CrossAxisAlignment.start,
      spacing: 2,
      children: [
        for (final linea in _todas ? lineas : lineas.take(_aLaVista))
          Text(linea, style: Theme.of(context).textTheme.bodySmall),
        if (lineas.length > _aLaVista)
          TextButton(
            onPressed: () => setState(() => _todas = !_todas),
            child: Text(_todas ? 'Ver menos' : 'Ver ${cifra(lineas.length - _aLaVista)} más'),
          ),
      ],
    );
  }
}

class _Renglon extends StatelessWidget {
  const _Renglon({required this.texto, required this.cantidad, this.marca});

  final Color? marca;
  final Widget texto;
  final String cantidad;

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
          ],
        ),
      ),
    );
  }
}
