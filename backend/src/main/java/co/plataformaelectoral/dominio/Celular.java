package co.plataformaelectoral.dominio;

import java.util.regex.Pattern;

/** Reglas del celular. Es opcional: uno mal leído nunca manda un apoyo a revisión. */
final class Celular {

    private static final Pattern FORMA = Pattern.compile("3[0-9]{9}");
    private static final Pattern SEPARADORES = Pattern.compile("[-.()\\s]");
    private static final Pattern INDICATIVO = Pattern.compile("^\\+?57(?=3[0-9]{9}$)");

    private Celular() {
    }

    /** Lo que vino en un documento: "300 000-0001" queda 3000000001, y si no se entiende se guarda como llegó. */
    static String deDocumento(String texto) {
        String numero = INDICATIVO.matcher(SEPARADORES.matcher(Textos.limpiar(texto)).replaceAll("")).replaceFirst("");
        return FORMA.matcher(numero).matches() ? numero : Textos.opcional(texto);
    }

    /** Lo que escribe una persona: si está mal, ahí mismo lo puede corregir o dejar vacío. */
    static String digitado(String texto) {
        String celular = deDocumento(texto);
        if (celular != null && !FORMA.matcher(celular).matches()) {
            throw ReglaIncumplida.datoInvalido(
                    "El celular debe tener 10 dígitos y empezar por 3. Si no lo tienes, déjalo vacío.");
        }
        return celular;
    }
}
