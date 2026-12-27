package co.plataformaelectoral.dominio;

import java.util.regex.Matcher;
import java.util.regex.Pattern;

/** Identifica a un líder en todas las campañas y entregas, tenga cédula o no: "L-0042". */
public record CodigoLider(long numero) {

    private static final Pattern FORMA = Pattern.compile("[Ll]?-?0*([1-9][0-9]{0,8})");

    /** Acepta "L-0042", "l42" y "42": la gente lo va a escribir de varias formas. */
    public static CodigoLider de(String texto) {
        Matcher forma = FORMA.matcher(Textos.limpiar(texto));
        if (!forma.matches()) {
            throw ReglaIncumplida.datoInvalido("El código de un líder se escribe así: L-0042.");
        }
        return new CodigoLider(Long.parseLong(forma.group(1)));
    }

    @Override
    public String toString() {
        return "L-%04d".formatted(numero);
    }
}
