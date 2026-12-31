import 'package:go_router/go_router.dart';
import 'package:material_ui/material_ui.dart';

import '../comun/estados.dart';
import '../comun/formatos.dart';
import '../comun/pedir_nombre.dart';
import '../datos/api.dart';
import '../datos/modelos.dart';
import '../resultados/seleccion.dart';
import '../tema.dart';
import 'por_aclarar.dart';
import 'vigilar_alertas.dart';

/// Las alertas sin atender, completas. Va en la entrada, que es interna: nunca se le muestra a un candidato.
class PanelDeAlertas extends StatelessWidget {
  const PanelDeAlertas({required this.api, super.key});

  final Api api;

  @override
  Widget build(BuildContext context) => VigilarAlertas(
    api: api,
    construir: (alertas, error, consultar) => Column(
      crossAxisAlignment: CrossAxisAlignment.stretch,
      spacing: 12,
      children: [
        // Sin esto, un fallo se vería igual que "no hay alertas".
        if (error != null)
          Wrap(
            crossAxisAlignment: WrapCrossAlignment.center,
            spacing: 8,
            children: [
              Text('No se pudo revisar si hay alertas. $error'),
              TextButton(onPressed: consultar, child: const Text('Intentar otra vez')),
            ],
          ),
        for (final alerta in alertas ?? const <Alerta>[])
          _TarjetaDeAlerta(
            key: ValueKey((alerta.una.liderId, alerta.otra.liderId)),
            api: api,
            alerta: alerta,
            alAtender: consultar,
          ),
        if (alertas != null) PorAclarar(api: api, alertas: alertas, alResolver: consultar),
      ],
    ),
  );
}

class _TarjetaDeAlerta extends StatelessWidget {
  const _TarjetaDeAlerta({required this.api, required this.alerta, required this.alAtender, super.key});

  final Api api;
  final Alerta alerta;
  final VoidCallback alAtender;

  @override
  Widget build(BuildContext context) {
    final textos = Theme.of(context).textTheme;
    return Semantics(
      container: true,
      liveRegion: true,
      child: Material(
        color: Colores.papel,
        clipBehavior: Clip.antiAlias,
        shape: RoundedRectangleBorder(
          side: const BorderSide(color: Colores.alerta, width: 2),
          borderRadius: BorderRadius.circular(8),
        ),
        child: Column(
          crossAxisAlignment: CrossAxisAlignment.stretch,
          children: [
            ColoredBox(
              color: Colores.alerta,
              child: Padding(
                padding: const EdgeInsets.symmetric(horizontal: 16, vertical: 12),
                child: Row(
                  spacing: 10,
                  children: [
                    const Icon(Icons.warning_rounded, color: Colores.papel),
                    Expanded(
                      child: Text(switch (alerta.tipo) {
                        TipoAlerta.mismoLider => 'Un líder está en dos campañas',
                        TipoAlerta.posibleMismoLider => 'Un líder puede estar en dos campañas',
                        TipoAlerta.personasEnComun => 'Dos campañas tienen a las mismas personas',
                        TipoAlerta.desconocida => 'Alerta entre dos campañas',
                      }, style: textos.titleMedium?.copyWith(color: Colores.papel)),
                    ),
                  ],
                ),
              ),
            ),
            Padding(
              padding: const EdgeInsets.all(16),
              child: Column(
                crossAxisAlignment: CrossAxisAlignment.start,
                spacing: 12,
                children: [
                  Text(alerta.explicacion, style: textos.bodyLarge),
                  if (alerta.tipo == TipoAlerta.posibleMismoLider)
                    BotonesParaAclarar(
                      api: api,
                      unLiderId: alerta.una.liderId,
                      otroLiderId: alerta.otra.liderId,
                      alResolver: alAtender,
                    ),
                  Wrap(
                    spacing: 8,
                    runSpacing: 8,
                    children: [
                      for (final aparicion in [alerta.una, alerta.otra])
                        OutlinedButton(
                          onPressed: () =>
                              context.go(Seleccion.lider(aparicion.liderId).ruta(aparicion.campanaId, 'resultados')),
                          child: Text('Ver a ${aparicion.nombre} en ${aparicion.campana}'),
                        ),
                      if (alerta.personasEnComun > 0)
                        OutlinedButton(
                          onPressed: () => showDialog<void>(
                            context: context,
                            builder: (_) => _PersonasEnComun(api: api, alerta: alerta),
                          ),
                          child: Text('Ver ${contar(alerta.personasEnComun, 'persona', 'personas')} en común'),
                        ),
                      TextButton(onPressed: () => _atender(context), child: const Text('Ya la atendí')),
                    ],
                  ),
                ],
              ),
            ),
          ],
        ),
      ),
    );
  }

  Future<void> _atender(BuildContext context) async {
    final atendida = await pedirNombre<bool>(
      context,
      titulo: '¿Ya atendiste esta alerta?',
      detalle: 'Deja de salir. Si después empeora, por ejemplo porque entregan más, vuelve a salir.',
      etiqueta: 'Qué hiciste (opcional)',
      opcional: true,
      accion: 'Marcar como atendida',
      guardar: (nota) async {
        await api.atenderAlerta(alerta, nota);
        return true;
      },
    );
    if (atendida ?? false) alAtender();
  }
}

class _PersonasEnComun extends StatefulWidget {
  const _PersonasEnComun({required this.api, required this.alerta});

  final Api api;
  final Alerta alerta;

  @override
  State<_PersonasEnComun> createState() => _PersonasEnComunState();
}

class _PersonasEnComunState extends State<_PersonasEnComun> {
  late Future<List<PersonaEnComun>> _personas = widget.api.personasEnComun(widget.alerta);

  @override
  Widget build(BuildContext context) => AlertDialog(
    title: const Text('Están en las dos campañas'),
    content: SizedBox(
      width: 480,
      height: 420,
      child: Esperar(
        dato: _personas,
        alReintentar: () => setState(() {
          _personas = widget.api.personasEnComun(widget.alerta);
        }),
        construir: (context, personas) => ListView.separated(
          itemCount: personas.length,
          separatorBuilder: (_, _) => const Divider(),
          itemBuilder: (context, i) => Padding(
            padding: const EdgeInsets.symmetric(vertical: 8),
            child: Row(
              crossAxisAlignment: CrossAxisAlignment.start,
              spacing: 16,
              children: [
                SizedBox(
                  width: 112,
                  child: Text(
                    cedulaConPuntos(personas[i].cedula),
                    style: const TextStyle(fontFeatures: cifrasAlineadas),
                  ),
                ),
                // Si cada líder escribió un nombre distinto, se ven los dos: puede ser un dígito mal leído.
                Expanded(child: Text({personas[i].unNombre, personas[i].otroNombre}.nonNulls.join(' / '))),
              ],
            ),
          ),
        ),
      ),
    ),
    actions: [TextButton(onPressed: () => Navigator.pop(context), child: const Text('Cerrar'))],
  );
}
