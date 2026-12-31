package co.plataformaelectoral.dominio;

/**
 * Quién respalda al candidato.
 *
 * @param partido    solo si es de un partido
 * @param agrupacion el nombre de la coalición o del grupo que recogió firmas
 */
public record Aval(Tipo tipo, Partido partido, String agrupacion) {

    public enum Tipo {
        PARTIDO,
        COALICION,
        FIRMAS
    }

    public static Aval dePartido(Partido partido) {
        return new Aval(Tipo.PARTIDO, partido, null);
    }

    public static Aval deCoalicion(String nombre) {
        return new Aval(Tipo.COALICION, null, Textos.nombreObligatorio(nombre, "de la coalición"));
    }

    public static Aval porFirmas(String nombre) {
        return new Aval(Tipo.FIRMAS, null, Textos.nombreObligatorio(nombre, "del grupo que recoge las firmas"));
    }
}
