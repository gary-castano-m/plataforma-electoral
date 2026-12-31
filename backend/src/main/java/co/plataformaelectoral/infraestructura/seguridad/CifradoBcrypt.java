package co.plataformaelectoral.infraestructura.seguridad;

import org.springframework.security.crypto.factory.PasswordEncoderFactories;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Component;

import co.plataformaelectoral.aplicacion.puertos.Cifrado;

/**
 * Bcrypt es lento a propósito: a quien se robe la base le tomaría años probar contraseñas. Lo guardado empieza por
 * "{bcrypt}", así que el día que haya algo mejor se cambia sin invalidar las que ya existen.
 */
@Component
class CifradoBcrypt implements Cifrado {

    private final PasswordEncoder cifrador = PasswordEncoderFactories.createDelegatingPasswordEncoder();

    @Override
    public String cifrar(String clave) {
        return cifrador.encode(clave);
    }

    @Override
    public boolean coincide(String clave, String cifrada) {
        return cifrador.matches(clave, cifrada);
    }
}
