package co.plataformaelectoral.aplicacion;

import java.time.Clock;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import java.util.stream.Collectors;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import co.plataformaelectoral.aplicacion.puertos.Actividades;
import co.plataformaelectoral.aplicacion.puertos.Cifrado;
import co.plataformaelectoral.aplicacion.puertos.Usuarios;
import co.plataformaelectoral.dominio.Campana;
import co.plataformaelectoral.dominio.Clave;
import co.plataformaelectoral.dominio.ReglaIncumplida;
import co.plataformaelectoral.dominio.Rol;
import co.plataformaelectoral.dominio.Usuario;

/** Quién puede entrar y a qué campañas. Solo para el administrador. */
@Service
@Transactional
public class GestionUsuarios {

    private final Usuarios usuarios;
    private final Actividades actividades;
    private final GestionCampanas campanas;
    private final Cifrado cifrado;
    private final Clock reloj;

    public GestionUsuarios(
            Usuarios usuarios, Actividades actividades, GestionCampanas campanas, Cifrado cifrado, Clock reloj) {
        this.usuarios = usuarios;
        this.actividades = actividades;
        this.campanas = campanas;
        this.cifrado = cifrado;
        this.reloj = reloj;
    }

    public ClaveEntregada crear(String usuario, String nombre, Rol rol, Set<UUID> deCampanas) {
        Usuario nuevo = Usuario.nuevo(usuario, nombre, rol, deCampanas, reloj.instant());
        exigirLibre(nuevo);
        exigirQueExistan(nuevo.campanas());
        String clave = Clave.temporal();
        usuarios.guardar(nuevo, cifrado.cifrar(clave));
        return new ClaveEntregada(nuevo, clave);
    }

    /** Vale desde ya, también para quien esté adentro en este momento. */
    public Usuario cambiar(UUID id, String usuario, String nombre, Rol rol, Set<UUID> deCampanas) {
        Usuario cambiado = buscar(id).con(usuario, nombre, rol, deCampanas);
        exigirLibre(cambiado);
        exigirQueExistan(cambiado.campanas());
        usuarios.actualizar(cambiado);
        return cambiado;
    }

    public Usuario activar(UUID id, boolean si) {
        Usuario cambiado = buscar(id).activar(si);
        usuarios.actualizar(cambiado);
        return cambiado;
    }

    /** Para quien olvidó la suya. Las sesiones que tuviera abiertas se cierran. */
    public ClaveEntregada darClaveTemporal(UUID id) {
        Usuario usuario = buscar(id);
        if (usuario.rol() == Rol.ADMINISTRADOR) {
            throw ReglaIncumplida.conflicto("Tu contraseña la cambias tú mismo, en \"Cambiar contraseña\".");
        }
        return entregar(usuario);
    }

    @Transactional(readOnly = true)
    public List<Usuario> listar() {
        return usuarios.listar();
    }

    @Transactional(readOnly = true)
    public List<Actividad> actividad(UUID id, int pagina, int tamano) {
        return actividades.listar(buscar(id).id(), pagina, tamano);
    }

    /**
     * Al encender la plataforma. Le da una contraseña temporal al administrador mientras no haya escogido la suya, o
     * si se pide recuperarla. Si no hace falta, no devuelve nada.
     */
    public Optional<ClaveEntregada> prepararAdministrador(String usuario, boolean recuperar) {
        Optional<Usuario> actual = usuarios.administrador();
        if (actual.isEmpty()) {
            Usuario nuevo = Usuario.administrador(usuario, reloj.instant());
            String clave = Clave.temporal();
            usuarios.guardar(nuevo, cifrado.cifrar(clave));
            return Optional.of(new ClaveEntregada(nuevo, clave));
        }
        return actual.filter(quien -> recuperar || quien.debeCambiarClave()).map(this::entregar);
    }

    private ClaveEntregada entregar(Usuario usuario) {
        Usuario cambiado = usuario.conOtraClave(true);
        String clave = Clave.temporal();
        usuarios.cambiarClave(cambiado, cifrado.cifrar(clave));
        return new ClaveEntregada(cambiado, clave);
    }

    private void exigirLibre(Usuario usuario) {
        boolean ocupado = usuarios.listar().stream()
                .anyMatch(otro -> otro.usuario().equals(usuario.usuario()) && !otro.id().equals(usuario.id()));
        if (ocupado) {
            throw ReglaIncumplida.conflicto("Ya hay alguien con el usuario \"" + usuario.usuario() + "\". Escoge otro.");
        }
    }

    private void exigirQueExistan(Set<UUID> deCampanas) {
        Set<UUID> todas = campanas.listar().stream().map(Campana::id).collect(Collectors.toSet());
        if (!todas.containsAll(deCampanas)) {
            throw ReglaIncumplida.noEncontrado("No existe esa campaña.");
        }
    }

    private Usuario buscar(UUID id) {
        return usuarios.buscar(id).orElseThrow(() -> ReglaIncumplida.noEncontrado("No existe ese usuario."));
    }
}
