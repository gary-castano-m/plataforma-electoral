# 0022. Una lista de puestos de votación para todas las campañas

- Fecha: 2026-12-27
- Estado: propuesta (se aprueba al unir su pull request)

## Contexto

Gary pidió tener listos los puestos de todos los municipios de Bolívar para la gobernación. Al reunirlos apareció un problema: la Registraduría escribe distinto algunos municipios. Una campaña de Santa Cruz de Mompox habría descontado a quien vota en `MOMPOS`.

## Decisión

- **Una tabla común.** Los puestos son información pública y no dependen de ninguna campaña.
- **Una lista por elección y una sola vigente.** Hoy rige la de 2026 y la de 2023 queda guardada. La de 2027 la reemplazará, y siempre queda claro con cuál se trabajó.
- **La lista entra con una migración.** Llega sola al encender la plataforma, en el PC y en la nube, y sus cambios quedan en Git.
- **Los nombres distintos se igualan en un solo lugar**, la función `clave_lugar`, que ya usaban el territorio y la alerta de campañas rivales.
- **La localidad de la lista es una sugerencia.** El veredicto usa lo que diga una persona. El Concejo de Cartagena aprobó pasar de 3 a 5 localidades y falta confirmar con cuáles se eligen ediles en 2027.

## Consecuencias

- La lista de 2026 trae zona y código del puesto; la de 2023, no. Las dos pueden tener nombres cortados. Lo dudoso va marcado en `porComprobar`.
- Entre 2023 y 2026 cambió el nombre de 16 puestos. Si una hoja usa el nombre viejo, el sistema no lo relaciona con el nuevo.
- Que un puesto no esté en la lista no descuenta a nadie: la lista es de otra elección.
- Los nombres distintos se revisaron solo para Bolívar. Otro departamento necesita la misma revisión.
