# 0021. Ficha del candidato y color de su partido

- Fecha: 2026-12-27
- Estado: propuesta (se aprueba al unir su pull request)

## Contexto

Al negociar con un candidato hay que preguntarle para qué cargo es la campaña, dónde y con qué partido. Antes se escribía un nombre a mano, como "Edil - Eva Gil", y el cargo y el territorio se decían después en otra ventana.

## Decisión

- **Una sola ficha:** cargo, candidato, departamento, municipio y localidad si el cargo los necesita, y partido. De ahí sale el nombre de la campaña.
- **El partido se escoge de una lista.** También puede ser una coalición, ir por firmas o no saberse todavía, porque los avales se definen meses después de empezar.
- **La lista está en la base de datos** (`partido`), no en la web. A un partido que pierde la personería se le pone `vigente = false`: deja de ofrecerse, y sus campañas lo conservan.
- **El color del partido solo cambia la barra de arriba, los botones y los enlaces.** Nunca la situación de un registro ni las alertas: el rojo de un partido no puede parecer el rojo de un repetido.
- **El texto siempre se lee.** Sobre el color va blanco o negro, y como letra el color se oscurece hasta tener un contraste de 4,5 a 1.
- **La pantalla de entrada queda neutra,** porque reúne campañas de varios partidos. No se usan logos.
- **El color se puede cambiar a mano** en cada campaña.

## De dónde sale la lista

[Tabla del Consejo Nacional Electoral](https://www.cne.gov.co/index.php/partidos-movimientos-politicos-y-grupos-significativos/778) actualizada el 25 de noviembre de 2026, con 27 organizaciones, más el Movimiento Bolivariano, [reconocido el 9 de diciembre](https://www.infobae.com/colombia/2026/12/10/cne-le-devuelve-la-personeria-juridica-al-movimiento-bolivariano-de-carlos-alonso-lucio-nuevo-presidente-de-asocajas/).

Cinco llevan una advertencia que se ve al escogerlos: La Fuerza y Oxígeno ([el CNE decide en 2027](https://www.elespectador.com/politica/estos-son-los-procesos-definira-el-cne-en-2027-esta-el-partido-de-de-la-espriella/) si conservan la personería), Ecologista y Esperanza Democrática (la tabla los trae, pero [la prensa](https://www.elnuevosiglo.com.co/politica/22-partidos-con-personeria-juridica-pueden-avalar-candidatos-en-regionales-del-2027) dice que la perdieron) y el Bolivariano.

El color se midió en el logo de esa misma tabla. En los que tienen varios se escogió uno, y el rojo del Liberal y el de La Fuerza se oscurecieron un poco para que se lea el blanco encima. Libres, Unidad en Minga, Esperanza Democrática y el Bolivariano no tienen logo ahí: quedan neutros.

## Consecuencias

- Hay que revisar la lista antes de las inscripciones de 2027. Se actualiza con otra migración.
- Si cambian el candidato o el cargo, cambia el nombre de la campaña, y su carpeta de listados debe llamarse igual ([decisión 0018](0018-listados-por-campana.md)). La ficha lo avisa.
- La ficha propone Bolívar y Cartagena, y se pueden cambiar. Los municipios de Bolívar y las localidades de Cartagena se sugieren al escribir. Los demás se escriben, y también una localidad nueva, porque faltan por confirmar las de 2027.
- La ficha se puede cambiar durante la presentación, para mostrarle al candidato cómo queda con su cargo y su partido.
