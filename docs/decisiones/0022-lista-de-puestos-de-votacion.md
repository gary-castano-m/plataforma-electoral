# 0022. Una lista de puestos de votación para todas las campañas

- Fecha: 2026-12-27
- Estado: propuesta (se aprueba al unir su pull request)

## Contexto

Gary pidió tener listos los puestos de todos los municipios de Bolívar para la gobernación. Al reunirlos apareció un problema: la Registraduría escribe distinto algunos municipios. Una campaña de Santa Cruz de Mompox habría descontado a quien vota en `MOMPOS`.

## Decisión

- **Una tabla común.** Los puestos son información pública y no dependen de ninguna campaña.
- **Una lista por elección y una sola vigente.** Así la de 2027 reemplaza a la de 2023 y queda claro con cuál se trabajó.
- **La lista entra con una migración.** Llega sola al encender la plataforma, en el PC y en la nube, y sus cambios quedan en Git.
- **Los nombres distintos se igualan en un solo lugar**, la función `clave_lugar`, que ya usaban el territorio y la alerta de campañas rivales.
- **La localidad de la lista es una sugerencia.** El veredicto usa lo que diga una persona. El Concejo de Cartagena aprobó pasar de 3 a 5 localidades y falta confirmar con cuáles se eligen ediles en 2027.

## Consecuencias

- La lista de 2023 no trae zona ni código del puesto, y puede tener nombres cortados. Van marcados en `porComprobar`.
- Que un puesto no esté en la lista no descuenta a nadie: la lista es de otra elección.
- Los nombres distintos se revisaron solo para Bolívar. Otro departamento necesita la misma revisión.
