package co.plataformaelectoral.dominio;

/**
 * Dónde tiene que votar una persona para que le sirva a la campaña.
 *
 * @param municipio {@code null} si vota todo el departamento
 * @param localidad {@code null} si vota todo el municipio
 */
public record Territorio(Cargo cargo, String departamento, String municipio, String localidad) {

    public enum Cargo {
        EDIL("Edil", "de edil"),
        CONCEJO("Concejo", "al concejo"),
        ALCALDIA("Alcaldía", "a la alcaldía"),
        ASAMBLEA("Asamblea", "a la asamblea"),
        GOBERNACION("Gobernación", "a la gobernación");

        private final String nombre;
        private final String enPalabras;

        Cargo(String nombre, String enPalabras) {
            this.nombre = nombre;
            this.enPalabras = enPalabras;
        }
    }

    /** Lo que ese cargo no necesita se ignora: a una gobernación no le importa el municipio. */
    public static Territorio de(Cargo cargo, String departamento, String municipio, String localidad) {
        boolean todoElDepartamento = cargo == Cargo.ASAMBLEA || cargo == Cargo.GOBERNACION;
        return new Territorio(
                cargo,
                Textos.nombreObligatorio(departamento, "del departamento"),
                todoElDepartamento ? null : Textos.nombreObligatorio(municipio, "del municipio"),
                cargo == Cargo.EDIL ? Textos.nombreObligatorio(localidad, "de la localidad") : null);
    }

    /** "Edil - Eva Gil": el mismo nombre que lleva la carpeta de sus listados. */
    String nombreDeCampana(String candidato) {
        return cargo.nombre + " - " + candidato;
    }

    /** "a la alcaldía de Cartagena" */
    public String enPalabras() {
        return cargo.enPalabras + " de "
                + (localidad != null ? localidad + ", " + municipio : municipio != null ? municipio : departamento);
    }
}
