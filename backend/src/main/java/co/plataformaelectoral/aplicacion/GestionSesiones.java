package co.plataformaelectoral.aplicacion;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.Optional;
import java.util.UUID;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import co.plataformaelectoral.aplicacion.puertos.Actividades;
import co.plataformaelectoral.aplicacion.puertos.Cifrado;
import co.plataformaelectoral.aplicacion.puertos.Usuarios;
import co.plataformaelectoral.dominio.Clave;
import co.plataformaelectoral.dominio.ReglaIncumplida;
import co.plataformaelectoral.dominio.Usuario;

/** Entrar, seguir adentro y cambiar la contraseña propia. */
@Service
@Transactional
public class GestionSesiones {

    static final int FALLOS_PERMITIDOS = 5;
    static final Duration ESPERA = Duration.ofMinutes(5);

    private final Usuarios usuarios;
    private final Actividades actividades;
    private final Cifrado cifrado;
    private final Clock reloj;
    /** Una que nadie tiene. Ver {@link #entrar}. */
    private final String claveDeNadie;

    public GestionSesiones(Usuarios usuarios, Actividades actividades, Cifrado cifrado, Clock reloj) {
        this.usuarios = usuarios;
        this.actividades = actividades;
        this.cifrado = cifrado;
        this.reloj = reloj;
        this.claveDeNadie = cifrado.cifrar(Clave.temporal());
    }

    /**
     * Vacío si no puede entrar, sin decir por qué: contestar distinto cuando el usuario no existe serviría para
     * averiguar quiénes tienen uno. Por lo mismo se hace el cálculo de la contraseña aunque no haya con qué
     * compararla: si no, la respuesta llegaría antes y lo delataría.
     *
     * <p>No lanza un error, porque eso desharía la cuenta de los fallos.
     */
    public Optional<Usuario> entrar(String usuario, String clave) {
        Instant ahora = reloj.instant();
        Usuarios.Credencial credencial = usuarios.buscarParaEntrar(Usuario.normalizar(usuario)).orElse(null);
        boolean coincide = cifrado.coincide(
                clave == null ? "" : clave, credencial == null ? claveDeNadie : credencial.claveCifrada());
        if (credencial == null || estaBloqueado(credencial, ahora)) {
            return Optional.empty();
        }
        Usuario quien = credencial.usuario();
        if (!coincide) {
            anotarFallo(credencial, ahora);
            return Optional.empty();
        }
        if (!quien.activo()) {
            return Optional.empty();
        }
        usuarios.anotarEntrada(quien.id(), ahora);
        actividades.anotar(quien.id(), new Actividad("Entró", null, null, "/api/sesion", ahora));
        return Optional.of(quien);
    }

    /** Quien tiene una sesión abierta, como está ahora mismo. Vacío si lo desactivaron o cambió su contraseña. */
    @Transactional(readOnly = true)
    public Optional<Usuario> vigente(UUID id, int version) {
        return usuarios.buscar(id).filter(usuario -> usuario.activo() && usuario.version() == version);
    }

    /** Se pide la actual para que nadie la cambie en un computador que otro dejó abierto. Vacío si no es esa. */
    public Optional<Usuario> cambiarClave(UUID id, String actual, String nueva) {
        Instant ahora = reloj.instant();
        Usuarios.Credencial credencial = usuarios.buscarParaCambiarClave(id).orElseThrow();
        if (estaBloqueado(credencial, ahora)) {
            return Optional.empty();
        }
        if (!cifrado.coincide(actual == null ? "" : actual, credencial.claveCifrada())) {
            anotarFallo(credencial, ahora);
            return Optional.empty();
        }
        Clave.exigirQueSirva(nueva, credencial.usuario());
        if (nueva.equals(actual)) {
            throw ReglaIncumplida.datoInvalido("Esa es la misma contraseña. Escoge otra.");
        }
        Usuario cambiado = credencial.usuario().conOtraClave(false);
        usuarios.cambiarClave(cambiado, cifrado.cifrar(nueva));
        actividades.anotar(id, new Actividad("Cambió su contraseña", null, null, "/api/sesion/clave", ahora));
        return Optional.of(cambiado);
    }

    private void anotarFallo(Usuarios.Credencial credencial, Instant ahora) {
        int fallos = credencial.fallos() + 1;
        boolean bloquear = fallos >= FALLOS_PERMITIDOS;
        usuarios.anotarFallo(credencial.usuario().id(), bloquear ? 0 : fallos, bloquear ? ahora.plus(ESPERA) : null);
    }

    private static boolean estaBloqueado(Usuarios.Credencial credencial, Instant ahora) {
        return credencial.bloqueadoHasta() != null && ahora.isBefore(credencial.bloqueadoHasta());
    }
}
