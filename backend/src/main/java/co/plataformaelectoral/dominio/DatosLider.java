package co.plataformaelectoral.dominio;

/** Lo que se sabe de alguien al buscarlo en el directorio. Lo que falta va {@code null}. */
public record DatosLider(String cedula, String celular, String nombre) {

    public static DatosLider de(String cedula, String celular, String nombre) {
        return new DatosLider(
                Textos.opcional(cedula) == null ? null : Cedula.de(cedula).numero(),
                Celular.digitado(celular), Textos.opcional(nombre));
    }

    public boolean vacio() {
        return cedula == null && celular == null && nombre == null;
    }
}
