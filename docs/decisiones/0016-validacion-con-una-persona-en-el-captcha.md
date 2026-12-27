# 0016. La validación la prepara un programa y el captcha lo resuelve una persona

- Fecha: 2026-12-27
- Estado: propuesta (se aprueba al unir su pull request)

## Contexto

Para saber si un apoyo sirve hay que consultar la cédula en la página de la Registraduría, que pide un captcha. Hacerlo todo a mano es lento y se presta a errores al copiar. Gary decidió automatizar hasta el captcha y dejar que una persona lo resuelva siempre.

## Decisión

**La consulta**

- Playwright abre la página en un navegador visible, escribe la cédula y se detiene. La persona resuelve el captcha y consulta; el programa lee la respuesta.
- No se resuelve, evita ni disimula nada frente al captcha. Ante un bloqueo o un cambio en la página, el programa para.
- La respuesta se reconoce por los títulos que ve una persona (departamento, municipio, puesto), no por los nombres internos de la página, que cambian con cada rediseño.
- Que alguien no esté en el censo lo confirma la persona, porque le descuenta un registro a un líder.
- Se guarda una respuesta por cédula y por campaña, solo de personas que un líder entregó. Si el registro se corrige o se retira, la respuesta se borra.

**El territorio**

- Cada campaña dice su cargo y su territorio: edil, la localidad; concejo y alcaldía, el municipio; asamblea y gobernación, el departamento. Quien vota fuera no cuenta, queda a la vista y se explica.
- La localidad del puesto la dice una persona, una vez por puesto. Los listados oficiales de puestos (Divipole) la traen en la columna "comuna", así que más adelante se puede importar. Se puede corregir en cualquier momento: el Concejo de Cartagena aprobó en diciembre de 2026 pasar de tres a cinco localidades.
- Un registro ya confirmado se puede corregir, por si la cédula se leyó mal y el "error" no es del líder.

**Las fechas**

- Lo consultado antes del 30 de septiembre de 2027 es provisional. Los cambios de puesto cierran el 31 de agosto, pero [entran al censo definitivo el 30 de septiembre](https://www.registraduria.gov.co/Registraduria-Nacional-fijo-el-calendario-electoral-para-las-elecciones.html). Desde ese día se vuelve a consultar todo. La fecha se puede cambiar sin tocar el código.

## Riesgo legal que queda

Que una persona resuelva el captcha reduce el riesgo, pero no lo elimina. Antes de consultar datos de personas, un abogado debe responder:

1. Si las condiciones de uso de la página permiten que un programa la abra y lea la respuesta.
2. Si guardar el puesto de cada persona entregada choca con el artículo 213 del Código Electoral, que permite inspeccionar el censo pero no copiarlo.
3. Si la autorización que firma cada persona cubre consultar y guardar su lugar de votación (Ley 1581 de 2012). La intención de apoyo político es un dato sensible.

La vía sin esa duda es una solicitud formal a la Registraduría; sigue pendiente de decisión.

## Consecuencias

- La consulta pública no muestra el nombre, según las guías de prensa revisadas. Una cédula mal leída que exista de verdad solo se nota si el puesto no coincide con el de la hoja.
- Cada cédula necesita a una persona unos segundos. No es un proceso para dejar andando solo.
- El programa no se ha probado en la página oficial: solo en una inventada.
