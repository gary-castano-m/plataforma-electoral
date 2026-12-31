package co.plataformaelectoral.infraestructura.web;

import java.util.Set;

import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

import co.plataformaelectoral.aplicacion.GestionSesiones;
import co.plataformaelectoral.dominio.Permiso;
import co.plataformaelectoral.dominio.Rol;
import co.plataformaelectoral.dominio.Usuario;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.media.Schema;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Size;

/** Lo único que se puede pedir sin haber entrado, o antes de escoger la contraseña propia. */
@RestController
@RequestMapping("/api/sesion")
@Tag(name = "0. Entrar")
class SesionController {

    record Credenciales(
            @Size(max = 200) @Schema(example = "gary") String usuario, @Size(max = 200) String clave) {
    }

    record CambioDeClave(@Size(max = 200) String actual, @Size(max = 200) String nueva) {
    }

    record SesionRespuesta(
            String usuario, String nombre, Rol rol, @Schema(description = "Lo que la web le muestra") Set<Permiso> permisos,
            @Schema(description = "true: no puede hacer nada más hasta escoger la suya") boolean debeCambiarClave) {

        static SesionRespuesta de(Usuario u) {
            return new SesionRespuesta(u.usuario(), u.nombre(), u.rol(), u.rol().permisos(), u.debeCambiarClave());
        }
    }

    private final GestionSesiones gestion;
    private final Sesiones sesiones;

    SesionController(GestionSesiones gestion, Sesiones sesiones) {
        this.gestion = gestion;
        this.sesiones = sesiones;
    }

    @PostMapping
    @Operation(summary = "Entrar. Hazlo primero: sin sesión, las demás operaciones responden 401")
    SesionRespuesta entrar(
            @Valid @RequestBody Credenciales datos, HttpServletRequest pedido, HttpServletResponse respuesta) {
        Usuario usuario = gestion.entrar(datos.usuario(), datos.clave()).orElseThrow(() -> new AccesoNegado(
                HttpStatus.UNAUTHORIZED, "El usuario o la contraseña no son correctos. "
                        + "Después de 5 intentos fallidos hay que esperar 5 minutos."));
        sesiones.abrir(usuario, pedido, respuesta);
        return SesionRespuesta.de(usuario);
    }

    @GetMapping
    @Operation(summary = "Ver quién entró y qué puede hacer")
    SesionRespuesta ver(HttpServletRequest pedido) {
        return SesionRespuesta.de(exigir(pedido));
    }

    @PutMapping("/clave")
    @Operation(summary = "Cambiar la contraseña propia. Cierra las demás sesiones que tenga abiertas")
    SesionRespuesta cambiarClave(
            @Valid @RequestBody CambioDeClave datos, HttpServletRequest pedido, HttpServletResponse respuesta) {
        Usuario usuario = gestion.cambiarClave(exigir(pedido).id(), datos.actual(), datos.nueva())
                .orElseThrow(() -> new AccesoNegado(HttpStatus.FORBIDDEN, "La contraseña actual no es esa. "
                        + "Después de 5 intentos fallidos hay que esperar 5 minutos."));
        sesiones.abrir(usuario, pedido, respuesta);
        return SesionRespuesta.de(usuario);
    }

    @DeleteMapping
    @ResponseStatus(HttpStatus.NO_CONTENT)
    @Operation(summary = "Salir")
    void salir(HttpServletRequest pedido) {
        sesiones.cerrar(pedido);
    }

    private Usuario exigir(HttpServletRequest pedido) {
        return sesiones.actual().orElseThrow(() -> {
            sesiones.cerrar(pedido);
            return new AccesoNegado(HttpStatus.UNAUTHORIZED, "Tu sesión terminó. Entra otra vez.");
        });
    }
}
