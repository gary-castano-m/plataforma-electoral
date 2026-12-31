package co.plataformaelectoral.aplicacion;

import java.util.List;
import java.util.UUID;

/**
 * El resumido y, debajo, el detalle de cada persona del árbol. Es de uso interno: lleva la gente de varios líderes y dice
 * quién más entregó a cada uno. Para mostrarle a un líder está {@link ReporteDeLider}.
 *
 * @param personas las que se detallan, en el mismo orden de la tabla del resumido. Quien no tenga ningún registro
 *                 que pase el filtro solo sale en la tabla
 */
public record ReporteDetallado(Reporte resumen, FiltroDetalle filtro, List<Persona> personas) {

    /** Cuántos registros van cédula por cédula. */
    public long registros() {
        return personas.stream().flatMap(p -> p.detalle().secciones().stream()).mapToLong(s -> s.registros().size()).sum();
    }

    /**
     * @param encima            los que tiene por encima, del grupo hacia abajo; vacía si no tiene a nadie
     * @param propio            lo que entregó directamente
     * @param conSuGente        lo de él y todos los que tiene por debajo, o {@code null} si no tiene a nadie
     * @param calidadConSuGente igual que el anterior
     */
    public record Persona(
            UUID liderId, int nivel, String nombre, List<String> encima, Totales propio, Calidad calidad, Totales conSuGente,
            Calidad calidadConSuGente, ReporteDeLider.Detalle detalle) {
    }
}
