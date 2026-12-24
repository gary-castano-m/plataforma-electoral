package co.plataformaelectoral.dominio;

final class Textos {

    static final int LARGO_MAXIMO = 200;

    private Textos() {
    }

    /** Deja el texto como llegó, salvo el carácter nulo: algunos PDF lo traen y PostgreSQL no lo acepta. */
    static String original(String texto) {
        return texto == null ? "" : texto.replace("\0", "");
    }

    /** Quita espacios de sobra: "  Ana   Prueba " y "Ana Prueba" son el mismo nombre. */
    static String limpiar(String texto) {
        return original(texto).strip().replaceAll("\\s+", " ");
    }

    /** Un dato que puede faltar: vacío y ausente son lo mismo. */
    static String opcional(String texto) {
        String limpio = limpiar(texto);
        return limpio.isEmpty() ? null : limpio;
    }

    static String nombreObligatorio(String texto, String deQue) {
        String limpio = limpiar(texto);
        if (limpio.isEmpty()) {
            throw ReglaIncumplida.datoInvalido("Falta el nombre " + deQue + ".");
        }
        if (limpio.length() > LARGO_MAXIMO) {
            throw ReglaIncumplida.datoInvalido(
                    "El nombre " + deQue + " pasa de " + LARGO_MAXIMO + " caracteres.");
        }
        return limpio;
    }
}
