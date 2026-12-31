package co.plataformaelectoral.infraestructura.web;

import java.time.Clock;
import java.util.Map;
import java.util.UUID;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Component;
import org.springframework.web.method.HandlerMethod;
import org.springframework.web.servlet.HandlerInterceptor;
import org.springframework.web.servlet.HandlerMapping;

import co.plataformaelectoral.aplicacion.Actividad;
import co.plataformaelectoral.aplicacion.GestionActividad;
import co.plataformaelectoral.dominio.Permiso;
import co.plataformaelectoral.dominio.ReglaIncumplida;
import co.plataformaelectoral.dominio.Usuario;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;

/**
 * Por aquí pasa toda petición antes de llegar a su operación. Es un solo sitio a propósito: si cada operación revisara
 * por su cuenta, bastaría con que una lo olvidara.
 */
@Component
class Porteria implements HandlerInterceptor {

    /** Con este nombre las operaciones reciben a quien pide. */
    static final String QUIEN = "quien";

    private static final Logger REGISTRO = LoggerFactory.getLogger(Porteria.class);

    private final Sesiones sesiones;
    private final GestionActividad actividad;
    private final Clock reloj;

    Porteria(Sesiones sesiones, GestionActividad actividad, Clock reloj) {
        this.sesiones = sesiones;
        this.actividad = actividad;
        this.reloj = reloj;
    }

    @Override
    public boolean preHandle(HttpServletRequest pedido, HttpServletResponse respuesta, Object operacion) {
        if (!(operacion instanceof HandlerMethod metodo)) {
            return true;
        }
        Usuario usuario = sesiones.actual().orElseThrow(() -> {
            sesiones.cerrar(pedido);
            return new AccesoNegado(HttpStatus.UNAUTHORIZED, "Tu sesión terminó. Entra otra vez.");
        });
        if (usuario.debeCambiarClave()) {
            throw new AccesoNegado(HttpStatus.FORBIDDEN, "Antes de seguir, escoge tu propia contraseña.");
        }
        Exige exige = metodo.getMethodAnnotation(Exige.class);
        if (exige == null) {
            REGISTRO.error("A {} le falta @Exige: queda cerrada para todos.", metodo);
            throw new AccesoNegado(HttpStatus.FORBIDDEN, "Tu usuario no puede hacer eso.");
        }
        String campana = campana(pedido);
        // Va primero, y contesta igual que si la campaña no existiera: que exista es asunto de otro candidato.
        if (campana != null && !alcanza(usuario, campana)) {
            throw ReglaIncumplida.noEncontrado("No existe esa campaña.");
        }
        if (!usuario.puede(exige.value())) {
            throw new AccesoNegado(HttpStatus.FORBIDDEN, "Tu usuario no puede hacer eso.");
        }
        pedido.setAttribute(QUIEN, usuario);
        return true;
    }

    @Override
    public void afterCompletion(
            HttpServletRequest pedido, HttpServletResponse respuesta, Object operacion, Exception error) {
        if (error != null || respuesta.getStatus() >= 400
                || !(pedido.getAttribute(QUIEN) instanceof Usuario usuario)
                || !(operacion instanceof HandlerMethod metodo)) {
            return;
        }
        String que = metodo.getMethodAnnotation(Exige.class).anota();
        if (!que.isEmpty()) {
            String campana = campana(pedido);
            actividad.anotar(usuario, new Actividad(
                    que, campana == null ? null : UUID.fromString(campana), null, pedido.getRequestURI(), reloj.instant()));
        }
    }

    private static boolean alcanza(Usuario usuario, String campana) {
        if (usuario.puede(Permiso.ADMINISTRAR)) {
            return true;
        }
        try {
            return usuario.alcanza(UUID.fromString(campana));
        } catch (IllegalArgumentException noEsUnId) {
            return false;
        }
    }

    @SuppressWarnings("unchecked")
    private static String campana(HttpServletRequest pedido) {
        var partes = (Map<String, String>) pedido.getAttribute(HandlerMapping.URI_TEMPLATE_VARIABLES_ATTRIBUTE);
        return partes == null ? null : partes.get("campanaId");
    }
}
