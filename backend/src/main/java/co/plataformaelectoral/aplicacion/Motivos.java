package co.plataformaelectoral.aplicacion;

import java.text.Collator;
import java.util.Comparator;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.UUID;

/**
 * Lo que se le restó a cada líder y por qué, todavía sin sumar. Se busca una sola vez y de ahí sale la explicación de
 * uno, de un grupo o de toda la campaña.
 */
record Motivos(
        Map<UUID, Totales> totales, List<HojaRepetida> hojas, Map<UUID, Map<String, Long>> entregadoAntes,
        Map<UUID, Map<String, Long>> descartes, Map<UUID, Map<String, Long>> dondeVotan, List<ArchivoRepetido> archivos) {

    Explicacion explicar(Set<UUID> quienes) {
        return Explicacion.de(
                quienes.stream().map(id -> totales.getOrDefault(id, Totales.NADA)).reduce(Totales.NADA, Totales::mas),
                hojas.stream().filter(h -> quienes.contains(h.liderId())).toList(),
                sumar(entregadoAntes, quienes), sumar(descartes, quienes), sumar(dondeVotan, quienes),
                archivos.stream().filter(a -> quienes.contains(a.liderId())).toList());
    }

    /** De mayor a menor; los que empatan, en orden alfabético. */
    private static Map<String, Long> sumar(Map<UUID, Map<String, Long>> porLider, Set<UUID> quienes) {
        Map<String, Long> suma = new HashMap<>();
        quienes.stream().map(porLider::get).filter(Objects::nonNull)
                .forEach(suyo -> suyo.forEach((clave, cantidad) -> suma.merge(clave, cantidad, Long::sum)));
        Map<String, Long> enOrden = new LinkedHashMap<>();
        suma.entrySet().stream()
                .sorted(Map.Entry.<String, Long>comparingByValue(Comparator.reverseOrder())
                        .thenComparing(Map.Entry::getKey, Collator.getInstance(Locale.of("es", "CO"))))
                .forEach(e -> enOrden.put(e.getKey(), e.getValue()));
        return enOrden;
    }
}
