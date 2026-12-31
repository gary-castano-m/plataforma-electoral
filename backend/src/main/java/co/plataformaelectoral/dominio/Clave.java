package co.plataformaelectoral.dominio;

import java.nio.charset.StandardCharsets;
import java.security.SecureRandom;
import java.util.Locale;

/** Las reglas de una contraseña. */
public final class Clave {

    static final int LARGO_MINIMO = 12;
    /** El cálculo con el que se guarda (bcrypt) no mira más allá de 72 bytes. */
    private static final int BYTES_MAXIMOS = 72;
    /** Sin 0, 1, i, l ni o: alguien la va a copiar a mano. */
    private static final String LETRAS = "abcdefghjkmnpqrstuvwxyz23456789";
    private static final SecureRandom AZAR = new SecureRandom();

    private Clave() {
    }

    /** Importa el largo, no los símbolos raros: "tres gatos en la azotea" es mejor que "Gary2027*" y se recuerda. */
    public static void exigirQueSirva(String clave, Usuario deQuien) {
        String texto = clave == null ? "" : clave;
        if (texto.codePointCount(0, texto.length()) < LARGO_MINIMO) {
            throw ReglaIncumplida.datoInvalido("La contraseña debe tener al menos " + LARGO_MINIMO
                    + " caracteres. Sirve una frase: tres o cuatro palabras que no tengan que ver contigo.");
        }
        if (texto.getBytes(StandardCharsets.UTF_8).length > BYTES_MAXIMOS) {
            throw ReglaIncumplida.datoInvalido("La contraseña es demasiado larga. Usa máximo 70 caracteres.");
        }
        if (texto.toLowerCase(Locale.ROOT).contains(deQuien.usuario())) {
            throw ReglaIncumplida.datoInvalido("La contraseña no puede llevar tu usuario: es lo primero que alguien probaría.");
        }
        if (texto.codePoints().distinct().count() < 6) {
            throw ReglaIncumplida.datoInvalido("La contraseña repite muy pocos caracteres. Usa una frase.");
        }
    }

    /** Para que alguien entre la primera vez: "k7mp-x3qd-9hta". */
    public static String temporal() {
        StringBuilder clave = new StringBuilder();
        for (int i = 0; i < 12; i++) {
            if (i > 0 && i % 4 == 0) {
                clave.append('-');
            }
            clave.append(LETRAS.charAt(AZAR.nextInt(LETRAS.length())));
        }
        return clave.toString();
    }
}
