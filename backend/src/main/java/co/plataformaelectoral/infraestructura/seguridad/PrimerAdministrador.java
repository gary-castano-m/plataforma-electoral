package co.plataformaelectoral.infraestructura.seguridad;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.stereotype.Component;

import co.plataformaelectoral.aplicacion.GestionUsuarios;

/**
 * Alguien tiene que ser el primero en entrar. Su contraseña temporal sale en la consola, que solo ve quien enciende
 * la plataforma. Una fija, como "admin", la sabría cualquiera que lea el código.
 */
@Component
class PrimerAdministrador implements ApplicationRunner {

    private static final Logger REGISTRO = LoggerFactory.getLogger(PrimerAdministrador.class);

    private final GestionUsuarios usuarios;
    private final String usuario;
    private final boolean recuperar;

    PrimerAdministrador(
            GestionUsuarios usuarios,
            @Value("${plataforma.administrador.usuario}") String usuario,
            @Value("${plataforma.administrador.recuperar}") boolean recuperar) {
        this.usuarios = usuarios;
        this.usuario = usuario;
        this.recuperar = recuperar;
    }

    @Override
    public void run(ApplicationArguments argumentos) {
        usuarios.prepararAdministrador(usuario, recuperar).ifPresent(entregada -> REGISTRO.warn("""


                ------------------------------------------------------------
                  Para entrar por primera vez como administrador:

                      Usuario: {}
                      Clave:   {}

                  Al entrar te pide escoger la tuya, y esta deja de servir.
                ------------------------------------------------------------
                """, entregada.usuario().usuario(), entregada.clave()));
        if (recuperar) {
            REGISTRO.warn("Se cambió la contraseña del administrador porque RECUPERAR_ADMINISTRADOR está en true. "
                    + "Quítala antes de volver a encender, o se cambiará otra vez.");
        }
    }
}
