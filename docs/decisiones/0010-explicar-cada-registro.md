# 0010. Ningún total baja sin una explicación

- Fecha: 2026-12-24
- Estado: aceptada

## Contexto

Un líder presenta 75 registros y el sistema cuenta 45. Si no se explica la diferencia, parece un error o que se perdieron. Es una norma de todo el sistema: siempre se dice qué pasó con cada registro.

## Decisión

- La cuenta parte de lo presentado y resta motivo por motivo: `presentó = cuentan + repetidos + en revisión`.
- Al cerrar una entrega se escribe `informe.html` con esa cuenta, la razón de cada resta (qué hoja se repitió y dónde estaba) y lo que pasó con cada registro.
- Las copias exactas de un archivo también entran en la cuenta, aunque no se lean otra vez.
- Un archivo o una hoja que no se pudo leer sale en una lista aparte. No se inventa cuántos registros traía.
- El informe sale solo de los archivos de la entrega, así que se puede volver a generar.

## Consecuencias

- Los motivos se escriben para que los entienda un líder, no un programador.
- El informe es una foto del día en que se cerró la entrega. Si después se resuelve una duda, hay que volver a generarlo.
- Trae datos personales. Si más adelante se envía por correo, conviene mandar los totales y las razones, y dejar nombres y cédulas detrás del ingreso a la plataforma.
- La web y el backend deben mostrar la misma cuenta.
