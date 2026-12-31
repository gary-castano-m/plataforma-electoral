package co.plataformaelectoral.aplicacion;

import java.util.Locale;

/**
 * Cuántos registros hay en cada situación.
 *
 * @param validados  los que no se repiten y votan en el territorio de la campaña
 * @param duplicados los que el mismo líder ya había entregado
 * @param malEscritos los que en la hoja tienen un número que no puede ser una cédula
 * @param fueraDelCenso los que la Registraduría no encontró
 * @param fueraDelTerritorio los que votan donde el candidato no aspira
 * @param porComprobar de los que cuentan, los que todavía no se sabe si votan en el territorio de la campaña
 */
public record Totales(
        long validados, long sinValidar, long repetidosPrimero, long repetidosDespues, long duplicados, long porRevisar, long descartados,
        long malEscritos, long fueraDelCenso, long fueraDelTerritorio, long porComprobar) {

    public static final Totales NADA = new Totales(0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0);

    private static final Locale COLOMBIA = Locale.of("es", "CO");

    public Totales mas(Totales otros) {
        return new Totales(
                validados + otros.validados,
                sinValidar + otros.sinValidar,
                repetidosPrimero + otros.repetidosPrimero,
                repetidosDespues + otros.repetidosDespues,
                duplicados + otros.duplicados,
                porRevisar + otros.porRevisar,
                descartados + otros.descartados,
                malEscritos + otros.malEscritos,
                fueraDelCenso + otros.fueraDelCenso,
                fueraDelTerritorio + otros.fueraDelTerritorio,
                porComprobar + otros.porComprobar);
    }

    /** Todo lo que se entregó. */
    public long entregados() {
        return validados + sinValidar + repetidosPrimero + repetidosDespues + duplicados + porRevisar + descartados
                + malEscritos + fueraDelCenso + fueraDelTerritorio;
    }

    /** Los que suman a la campaña. Una persona repetida solo cuenta en el listado del primero. */
    public long cuentan() {
        return validados + sinValidar + repetidosPrimero;
    }

    /** Qué parte de lo entregado es una cantidad, de 0 a 100 y con un decimal. */
    public double porcentaje(long cantidad) {
        return entregados() == 0 ? 0 : Math.round(cantidad * 1000.0 / entregados()) / 10.0;
    }

    /** De los que cuentan, los que ya se sabe que votan en el territorio de la campaña. */
    public long sirven() {
        return cuentan() - porComprobar;
    }

    /** Los que todavía pueden llegar a servir: falta consultarlos, decir en qué localidad votan o revisarlos. */
    public long faltan() {
        return porComprobar + porRevisar;
    }

    /**
     * De todo lo entregado, qué parte le sirve de verdad a esta campaña. De 0 a 100, o {@code null} si no se sabe nada aún.
     *
     * <p>Solo entra lo comprobado. Así, mientras falten consultas el número únicamente puede subir, y nadie se ilusiona
     * con gente que después resulta votando en otra parte.
     */
    public Double aprovechamiento() {
        boolean nadaComprobado = sirven() + fueraDelCenso + fueraDelTerritorio == 0;
        return entregados() == 0 || nadaComprobado && faltan() > 0 ? null : porcentaje(sirven());
    }

    public String explicacionDelAprovechamiento() {
        if (entregados() == 0) {
            return "Todavía no hay registros para medir.";
        }
        String hasta = Calidad.enPorcentaje(porcentaje(sirven() + faltan()));
        String deCuantos = String.format(COLOMBIA, "%,d de %,d", sirven(), entregados());
        if (aprovechamiento() == null) {
            return String.format(COLOMBIA, "De %,d entregados, falta comprobar %,d. Puede llegar hasta %s.",
                    entregados(), faltan(), hasta);
        }
        if (faltan() > 0) {
            return deCuantos + " entregados ya se sabe que le sirven a esta campaña. "
                    + String.format(COLOMBIA, faltan() == 1 ? "%,d registro falta por comprobar" : "%,d registros faltan por comprobar", faltan())
                    + ": puede subir hasta " + hasta + ".";
        }
        return deCuantos + " entregados le " + (sirven() == 1 ? "sirve" : "sirven")
                + " a esta campaña: " + (sirven() == 1 ? "puede" : "pueden") + " votar en su territorio.";
    }

    public String descripcion() {
        if (entregados() == 0) {
            return "Todavía no ha entregado registros.";
        }
        return String.format(COLOMBIA,
                "Entregó %,d y cuentan %,d (%.1f %%). Validados: %,d. Sin repetir, por validar: %,d. Repetidos que entregó primero: %,d. "
                        + "Repetidos que otro entregó antes: %,d. "
                        + "Duplicados de su propia entrega: %,d. Por revisar: %,d. Descartados: %,d. Con la cédula mal escrita: %,d. "
                        + "Fuera del censo: %,d. Votan en otra parte: %,d.",
                entregados(), cuentan(), porcentaje(cuentan()),
                validados, sinValidar, repetidosPrimero, repetidosDespues, duplicados, porRevisar, descartados,
                malEscritos, fueraDelCenso, fueraDelTerritorio);
    }
}
