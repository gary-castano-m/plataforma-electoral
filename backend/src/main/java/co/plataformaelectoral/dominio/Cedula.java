package co.plataformaelectoral.dominio;

import java.util.Optional;
import java.util.regex.Pattern;

/**
 * Un número de cédula con forma válida. Si existe el objeto, el número ya pasó la regla:
 * nadie más tiene que volver a revisarlo.
 *
 * <p>Que tenga forma válida no significa que exista: eso lo dirá la Registraduría.
 */
public record Cedula(String numero) {

    /** De 6 a 8 dígitos, o de 10 si empieza por 1. Uno de 10 que empieza por 3 es un celular. */
    private static final Pattern FORMA = Pattern.compile("[1-9][0-9]{5,7}|1[0-9]{9}");

    /** Puntos, comas y espacios que la gente usa para separar los miles. */
    private static final Pattern SEPARADORES = Pattern.compile("[.,\\s]");

    public Cedula {
        if (numero == null || !FORMA.matcher(numero).matches()) {
            throw ReglaIncumplida.datoInvalido(
                    "La cédula debe tener de 6 a 8 dígitos, o 10 dígitos si empieza por 1.");
        }
    }

    public static Cedula de(String texto) {
        return new Cedula(sinSeparadores(texto));
    }

    /** Para lo que se leyó de un documento: ahí una cédula dudosa no es un error, es algo por revisar. */
    public static Optional<Cedula> siEsValida(String texto) {
        String numero = sinSeparadores(texto);
        return FORMA.matcher(numero).matches() ? Optional.of(new Cedula(numero)) : Optional.empty();
    }

    /** Qué tiene de malo un número que no puede ser una cédula, para explicarlo: "tiene 9 dígitos". */
    static String defecto(String texto) {
        String numero = sinSeparadores(texto);
        int digitos = numero.length();
        if (!numero.matches("[0-9]+")) {
            return "no es un número";
        }
        if (digitos == 10 && numero.startsWith("3")) {
            return "parece un celular";
        }
        if (digitos == 10) {
            return "tiene 10 dígitos y no empieza por 1";
        }
        if (digitos < 6 || digitos > 8) {
            return "tiene " + digitos + (digitos == 1 ? " dígito" : " dígitos");
        }
        return "empieza por 0";
    }

    private static String sinSeparadores(String texto) {
        return texto == null ? "" : SEPARADORES.matcher(texto).replaceAll("");
    }
}
