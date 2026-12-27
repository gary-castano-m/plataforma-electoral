package co.plataformaelectoral.aplicacion;

/** En qué se parecen dos líderes de campañas distintas. */
public enum Parecido {
    /** Ya se dijo que son la misma persona. */
    CODIGO,
    CEDULA,
    CELULAR,
    NOMBRE,
    /** Uno tiene las palabras del otro, aunque cambie una letra: "Juan Peres" y "Juan Carlos Pérez Gómez". */
    NOMBRE_PARECIDO;

    String explicacion(String unNombre, String otroNombre) {
        return switch (this) {
            case CODIGO -> "Tienen el mismo código.";
            case CEDULA -> "Coincide la cédula.";
            case CELULAR -> "Coincide el celular.";
            case NOMBRE -> "Solo coincide el nombre.";
            case NOMBRE_PARECIDO -> "Los nombres se parecen: \"" + unNombre + "\" y \"" + otroNombre + "\".";
        };
    }
}
