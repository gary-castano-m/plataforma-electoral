package co.plataformaelectoral.aplicacion;

import java.util.Locale;

/**
 * Cuántos registros hay en cada situación.
 *
 * @param duplicados los que el mismo líder ya había entregado
 * @param malEscritos los que en la hoja tienen un número que no puede ser una cédula
 */
public record Totales(
        long sinValidar, long repetidosPrimero, long repetidosDespues, long duplicados, long porRevisar, long descartados,
        long malEscritos) {

    private static final Locale COLOMBIA = Locale.of("es", "CO");

    public Totales mas(Totales otros) {
        return new Totales(
                sinValidar + otros.sinValidar,
                repetidosPrimero + otros.repetidosPrimero,
                repetidosDespues + otros.repetidosDespues,
                duplicados + otros.duplicados,
                porRevisar + otros.porRevisar,
                descartados + otros.descartados,
                malEscritos + otros.malEscritos);
    }

    /** Todo lo que se entregó. */
    public long entregados() {
        return sinValidar + repetidosPrimero + repetidosDespues + duplicados + porRevisar + descartados
                + malEscritos;
    }

    /** Los que suman a la campaña. Una persona repetida solo cuenta en el listado del primero. */
    public long cuentan() {
        return sinValidar + repetidosPrimero;
    }

    /** Qué parte de lo entregado es una cantidad, de 0 a 100 y con un decimal. */
    public double porcentaje(long cantidad) {
        return entregados() == 0 ? 0 : Math.round(cantidad * 1000.0 / entregados()) / 10.0;
    }

    public String descripcion() {
        if (entregados() == 0) {
            return "Todavía no ha entregado registros.";
        }
        return String.format(COLOMBIA,
                "Entregó %,d y cuentan %,d (%.1f %%). Sin repetir, por validar: %,d. Repetidos que entregó primero: %,d. "
                        + "Repetidos que otro entregó antes: %,d. "
                        + "Duplicados de su propia entrega: %,d. Por revisar: %,d. Descartados: %,d. Con la cédula mal escrita: %,d.",
                entregados(), cuentan(), porcentaje(cuentan()),
                sinValidar, repetidosPrimero, repetidosDespues, duplicados, porRevisar, descartados,
                malEscritos);
    }
}
