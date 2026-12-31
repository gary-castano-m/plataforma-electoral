/// Los lugares que se pueden escoger en la ficha. El backend no distingue mayúsculas ni tildes al compararlos.
library;

const departamentos = [
  'Amazonas',
  'Antioquia',
  'Arauca',
  'Atlántico',
  'Bogotá D.C.',
  'Bolívar',
  'Boyacá',
  'Caldas',
  'Caquetá',
  'Casanare',
  'Cauca',
  'Cesar',
  'Chocó',
  'Córdoba',
  'Cundinamarca',
  'Guainía',
  'Guaviare',
  'Huila',
  'La Guajira',
  'Magdalena',
  'Meta',
  'Nariño',
  'Norte de Santander',
  'Putumayo',
  'Quindío',
  'Risaralda',
  'San Andrés',
  'Santander',
  'Sucre',
  'Tolima',
  'Valle del Cauca',
  'Vaupés',
  'Vichada',
];

/// Los de Bolívar. De los demás departamentos todavía no hay lista, y se escriben.
List<String> municipiosDe(String? departamento) => departamento == 'Bolívar' ? _municipiosDeBolivar : const [];

/// Las tres que traen los puestos de 2026. El Concejo aprobó pasar a cinco: por eso también se puede escribir otra.
List<String> localidadesDe(String municipio) => switch (_clave(municipio)) {
  'cartagena' || 'cartagena de indias' => const [
    'Histórica y del Caribe Norte',
    'De la Virgen y Turística',
    'Industrial y de la Bahía',
  ],
  _ => const [],
};

/// Las [opciones] que tienen lo escrito, sin contar mayúsculas ni tildes. Si ya está completo, no queda nada por sugerir.
Iterable<String> buscarLugar(List<String> opciones, String escrito) {
  final buscado = _clave(escrito);
  if (opciones.any((o) => _clave(o) == buscado)) return const [];
  return opciones.where((o) => _clave(o).contains(buscado));
}

String _clave(String texto) {
  const tildes = {'á': 'a', 'é': 'e', 'í': 'i', 'ó': 'o', 'ú': 'u', 'ü': 'u', 'ñ': 'n'};
  return texto.trim().toLowerCase().replaceAllMapped(RegExp('[áéíóúüñ]'), (letra) => tildes[letra[0]]!);
}

const _municipiosDeBolivar = [
  // Primero la capital, que es donde más se usa.
  'Cartagena',
  'Achí',
  'Altos del Rosario',
  'Arenal',
  'Arjona',
  'Arroyohondo',
  'Barranco de Loba',
  'Calamar',
  'Cantagallo',
  'Cicuco',
  'Clemencia',
  'Córdoba',
  'El Carmen de Bolívar',
  'El Guamo',
  'El Peñón',
  'Hatillo de Loba',
  'Magangué',
  'Mahates',
  'Margarita',
  'María la Baja',
  'Montecristo',
  'Morales',
  'Norosí',
  'Pinillos',
  'Regidor',
  'Río Viejo',
  'San Cristóbal',
  'San Estanislao',
  'San Fernando',
  'San Jacinto',
  'San Jacinto del Cauca',
  'San Juan Nepomuceno',
  'San Martín de Loba',
  'San Pablo',
  'Santa Catalina',
  'Santa Cruz de Mompox',
  'Santa Rosa',
  'Santa Rosa del Sur',
  'Simití',
  'Soplaviento',
  'Talaigua Nuevo',
  'Tiquisio',
  'Turbaco',
  'Turbaná',
  'Villanueva',
  'Zambrano',
];
