package co.plataformaelectoral.aplicacion;

import java.util.Locale;

import co.plataformaelectoral.dominio.UmbralCalidad;

/**
 * Separa dos preguntas que un solo porcentaje mezcla. La <b>calidad</b> habla del líder: si los registros son correctos,
 * voten donde voten. El <b>aprovechamiento</b> habla de dónde está su gente: cuántos votan en el territorio de esta campaña.
 *
 * <p>No entra nada que no sea culpa suya o que todavía no se sepa: ni los que faltan por revisar, ni los descartados, ni
 * los que él mismo entregó dos veces.
 *
 * @param enCenso       los que la Registraduría encontró, en cualquier parte del país
 * @param fueraDelCenso los que no encontró
 * @param malEscritos   los que en la hoja tienen un número que no puede ser una cédula
 * @param porConsultar  los que falta preguntar
 * @param enTerritorio  de los del censo, los que votan donde el candidato aspira
 * @param sinLocalidad  de los del censo, los que votan en un puesto del que falta decir la localidad
 * @param repetidos     los que también trajo otro líder. Solo se informan: no siempre son culpa suya
 */
public record Calidad(
        long enCenso, long fueraDelCenso, long malEscritos, long porConsultar, long enTerritorio, long sinLocalidad,
        long repetidos) {

    public static final Calidad NADA = new Calidad(0, 0, 0, 0, 0, 0, 0);

    private static final Locale COLOMBIA = Locale.of("es", "CO");

    public Calidad mas(Calidad otra) {
        return new Calidad(
                enCenso + otra.enCenso, fueraDelCenso + otra.fueraDelCenso, malEscritos + otra.malEscritos,
                porConsultar + otra.porConsultar, enTerritorio + otra.enTerritorio, sinLocalidad + otra.sinLocalidad,
                repetidos + otra.repetidos);
    }

    public long consultados() {
        return enCenso + fueraDelCenso;
    }

    /**
     * De 0 a 100 y con un decimal, o {@code null} si todavía no se puede saber.
     *
     * <p>Mientras falten consultas se supone que las que faltan saldrán como las ya hechas. Sin eso, los mal escritos,
     * que se conocen desde el primer día, pesarían de más: con 270 buenos, 30 mal escritos y solo 30 consultados daría
     * 50 % en lugar de 90 %.
     */
    public Double porcentaje() {
        long legibles = consultados() + porConsultar;
        if (legibles + malEscritos == 0 || consultados() == 0 && porConsultar > 0) {
            return null;
        }
        double encontrados = consultados() == 0 ? 0 : (double) enCenso / consultados();
        return redondear(encontrados * legibles / (legibles + malEscritos));
    }

    /** Faltan consultas, así que el número puede cambiar. */
    public boolean esEstimada() {
        return porConsultar > 0 && consultados() > 0;
    }

    /** De los correctos, qué parte vota donde el candidato aspira. {@code null} si todavía no se puede saber. */
    public Double aprovechamiento() {
        long conLugar = enCenso - sinLocalidad;
        return conLugar == 0 ? null : redondear((double) enTerritorio / conLugar);
    }

    public boolean porReevaluar(UmbralCalidad umbral) {
        return consultados() >= umbral.minimoConsultados() && porcentaje() < umbral.minima();
    }

    public String explicacion() {
        if (consultados() + porConsultar + malEscritos == 0) {
            return "Todavía no hay registros para medir.";
        }
        String malos = malEscritos == 0 ? "" : " " + cuantos(malEscritos, "tiene", "tienen") + " la cédula mal escrita en la hoja.";
        if (consultados() == 0 && porConsultar > 0) {
            return "Todavía no se sabe: falta consultar sus registros en la Registraduría." + malos;
        }
        String encontrados = consultados() == 0 ? ""
                : cuantos(enCenso, "aparece", "aparecen") + " en el censo, " + (enCenso == 1 ? "vote donde vote" : "voten donde voten")
                        + ", y " + cuantos(fueraDelCenso, "no aparece", "no aparecen") + ".";
        return porConsultar == 0
                ? "De " + cifra(consultados() + malEscritos) + ": " + (encontrados + malos).strip()
                : "Se han consultado " + cifra(consultados()) + " de " + cifra(consultados() + porConsultar) + ": " + encontrados
                        + malos + " Es una estimación hasta consultar los que faltan.";
    }

    public String explicacionDelAprovechamiento() {
        if (enCenso == 0) {
            return "Se sabe cuando la Registraduría diga dónde votan.";
        }
        String falta = sinLocalidad == 0 ? ""
                : " De " + cifra(sinLocalidad) + " falta decir en qué localidad queda el puesto, y no entran en la cuenta.";
        return "De " + cifra(enCenso - sinLocalidad) + " que aparecen en el censo, "
                + cuantos(enTerritorio, "vota", "votan") + " en el territorio de esta campaña." + falta;
    }

    public static String enPorcentaje(double numero) {
        return numero == Math.rint(numero)
                ? String.format(COLOMBIA, "%.0f %%", numero) : String.format(COLOMBIA, "%.1f %%", numero);
    }

    private static double redondear(double parte) {
        return Math.round(parte * 1000) / 10.0;
    }

    private static String cuantos(long numero, String uno, String varios) {
        return cifra(numero) + " " + (numero == 1 ? uno : varios);
    }

    private static String cifra(long numero) {
        return String.format(COLOMBIA, "%,d", numero);
    }
}
