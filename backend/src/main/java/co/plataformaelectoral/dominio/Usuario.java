package co.plataformaelectoral.dominio;

import java.time.Instant;
import java.util.Locale;
import java.util.Set;
import java.util.UUID;
import java.util.regex.Pattern;

/**
 * Alguien que puede entrar a la plataforma.
 *
 * @param usuario          con lo que entra: "marta.perez"
 * @param nombre           como se llama: "Marta Pérez"
 * @param campanas         a las que llega. Vacío en el administrador, que llega a todas
 * @param debeCambiarClave la que tiene se la dieron, y todavía no escoge la suya
 * @param version          sube al cambiar la contraseña o al desactivarlo, y así se cierran las sesiones abiertas
 * @param ultimaEntradaEn  {@code null} si nunca ha entrado
 */
public record Usuario(
        UUID id, String usuario, String nombre, Rol rol, Set<UUID> campanas, boolean activo, boolean debeCambiarClave,
        int version, Instant ultimaEntradaEn, Instant creadoEn) {

    private static final Pattern FORMA = Pattern.compile("[a-z0-9][a-z0-9._@-]{2,59}");

    public Usuario {
        campanas = Set.copyOf(campanas);
    }

    /** El único que no se crea desde la plataforma: aparece la primera vez que se enciende. */
    public static Usuario administrador(String usuario, Instant ahora) {
        String forma = formaDeEntrar(usuario);
        String nombre = forma.substring(0, 1).toUpperCase(Locale.ROOT) + forma.substring(1);
        return new Usuario(UUID.randomUUID(), forma, nombre, Rol.ADMINISTRADOR, Set.of(), true, true, 1, null, ahora);
    }

    public static Usuario nuevo(String usuario, String nombre, Rol rol, Set<UUID> campanas, Instant ahora) {
        exigirQueNoSeaAdministrador(rol);
        exigirCampanas(rol, campanas);
        return new Usuario(UUID.randomUUID(), formaDeEntrar(usuario), Textos.nombreObligatorio(nombre, "de la persona"),
                rol, campanas, true, true, 1, null, ahora);
    }

    /** Del administrador solo cambian el usuario y el nombre. */
    public Usuario con(String nuevoUsuario, String nuevoNombre, Rol nuevoRol, Set<UUID> nuevasCampanas) {
        if (rol != Rol.ADMINISTRADOR) {
            exigirQueNoSeaAdministrador(nuevoRol);
            exigirCampanas(nuevoRol, nuevasCampanas);
        } else if (nuevoRol != Rol.ADMINISTRADOR) {
            throw ReglaIncumplida.conflicto("El administrador no puede dejar de serlo: nadie más podría administrar.");
        }
        return new Usuario(id, formaDeEntrar(nuevoUsuario), Textos.nombreObligatorio(nuevoNombre, "de la persona"),
                nuevoRol, rol == Rol.ADMINISTRADOR ? Set.of() : nuevasCampanas, activo, debeCambiarClave, version,
                ultimaEntradaEn, creadoEn);
    }

    /** Al desactivarlo se cierran sus sesiones, y no reviven si después se activa. */
    public Usuario activar(boolean si) {
        if (rol == Rol.ADMINISTRADOR && !si) {
            throw ReglaIncumplida.conflicto("El administrador no se puede desactivar: nadie más podría administrar.");
        }
        return new Usuario(id, usuario, nombre, rol, campanas, si, debeCambiarClave, si ? version : version + 1,
                ultimaEntradaEn, creadoEn);
    }

    /** @param temporal si se la dio otra persona, y al entrar debe escoger la suya */
    public Usuario conOtraClave(boolean temporal) {
        return new Usuario(id, usuario, nombre, rol, campanas, activo, temporal, version + 1, ultimaEntradaEn, creadoEn);
    }

    /** Si esa campaña es de las suyas. */
    public boolean alcanza(UUID campanaId) {
        return rol == Rol.ADMINISTRADOR || campanas.contains(campanaId);
    }

    public boolean puede(Permiso permiso) {
        return rol.tiene(permiso);
    }

    /** Como se guarda y como se busca: "  Marta.Perez " es "marta.perez". */
    public static String normalizar(String usuario) {
        return Textos.limpiar(usuario).toLowerCase(Locale.ROOT);
    }

    private static String formaDeEntrar(String usuario) {
        String forma = normalizar(usuario);
        if (!FORMA.matcher(forma).matches()) {
            throw ReglaIncumplida.datoInvalido("El usuario tiene de 3 a 60 letras o números, sin tildes ni espacios. "
                    + "También puede llevar punto, guion o arroba: marta.perez.");
        }
        return forma;
    }

    private static void exigirQueNoSeaAdministrador(Rol rol) {
        if (rol == Rol.ADMINISTRADOR) {
            throw ReglaIncumplida.conflicto("Solo hay un administrador.");
        }
    }

    private static void exigirCampanas(Rol rol, Set<UUID> campanas) {
        if (rol.esDeUnaSolaCampana() && campanas.size() != 1) {
            throw ReglaIncumplida.datoInvalido("Un candidato o su asistente va en una sola campaña: la suya.");
        }
    }
}
