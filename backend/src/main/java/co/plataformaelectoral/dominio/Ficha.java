package co.plataformaelectoral.dominio;

import java.util.Locale;

/**
 * Lo que se le pregunta a un candidato para armar su campaña.
 *
 * @param aval  {@code null} mientras no se sepa: los avales se definen meses después de empezar
 * @param color {@code null} si la interfaz usa el del partido
 */
public record Ficha(String candidato, Territorio territorio, Aval aval, String color) {

    public static Ficha de(String candidato, Territorio territorio, Aval aval, String color) {
        String elegido = Textos.opcional(color);
        if (elegido != null && !elegido.matches("#[0-9A-Fa-f]{6}")) {
            throw ReglaIncumplida.datoInvalido("El color se escribe como #1F4E79.");
        }
        return new Ficha(Textos.nombreObligatorio(candidato, "del candidato"), territorio, aval,
                elegido == null ? null : elegido.toUpperCase(Locale.ROOT));
    }
}
