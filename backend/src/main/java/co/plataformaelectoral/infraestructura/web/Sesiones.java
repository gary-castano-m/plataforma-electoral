package co.plataformaelectoral.infraestructura.web;

import java.io.Serializable;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContext;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.web.context.HttpSessionSecurityContextRepository;
import org.springframework.stereotype.Component;

import co.plataformaelectoral.aplicacion.GestionSesiones;
import co.plataformaelectoral.dominio.Usuario;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import jakarta.servlet.http.HttpSession;

/**
 * Quién está pidiendo. El navegador solo guarda el número de su sesión, en una cookie que el código de la página no
 * puede leer; quién es queda de este lado.
 */
@Component
class Sesiones {

    /** Solo quién es: sus permisos se consultan en cada petición. Así, quitarle una campaña vale de inmediato. */
    record Entrada(UUID usuarioId, int version) implements Serializable {
    }

    private final GestionSesiones gestion;
    private final HttpSessionSecurityContextRepository repositorio = new HttpSessionSecurityContextRepository();

    Sesiones(GestionSesiones gestion) {
        this.gestion = gestion;
    }

    void abrir(Usuario usuario, HttpServletRequest pedido, HttpServletResponse respuesta) {
        // Un número nuevo: si alguien conocía el de antes de entrar, ya no le sirve.
        if (pedido.getSession(false) != null) {
            pedido.changeSessionId();
        }
        SecurityContext contexto = SecurityContextHolder.createEmptyContext();
        contexto.setAuthentication(UsernamePasswordAuthenticationToken.authenticated(
                new Entrada(usuario.id(), usuario.version()), null, List.of()));
        SecurityContextHolder.setContext(contexto);
        repositorio.saveContext(contexto, pedido, respuesta);
    }

    void cerrar(HttpServletRequest pedido) {
        HttpSession sesion = pedido.getSession(false);
        if (sesion != null) {
            sesion.invalidate();
        }
        SecurityContextHolder.clearContext();
    }

    /** Como está en este momento en la base, no como estaba al entrar. */
    Optional<Usuario> actual() {
        Authentication quien = SecurityContextHolder.getContext().getAuthentication();
        return quien != null && quien.getPrincipal() instanceof Entrada entrada
                ? gestion.vigente(entrada.usuarioId(), entrada.version())
                : Optional.empty();
    }
}
