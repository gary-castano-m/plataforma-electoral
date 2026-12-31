package co.plataformaelectoral.dominio;

import java.util.EnumSet;
import java.util.Set;

/** Los tipos de usuario. */
public enum Rol {
    /** El dueño de la plataforma. Hay uno solo y llega a todas las campañas. */
    ADMINISTRADOR(EnumSet.allOf(Permiso.class)),
    /** Trabaja para el administrador, en las campañas que él le asigne. */
    ASISTENTE(EnumSet.of(Permiso.VER, Permiso.RECIBIR, Permiso.PROCESAR)),
    /** Lo pone el candidato para recibir listados. Solo su campaña; no borra ni valida. */
    ASISTENTE_DE_CLIENTE(EnumSet.of(Permiso.VER, Permiso.RECIBIR)),
    /** El candidato. Solo mira, y solo su campaña. */
    CLIENTE(EnumSet.of(Permiso.VER));

    private final Set<Permiso> permisos;

    Rol(Set<Permiso> permisos) {
        this.permisos = permisos;
    }

    public Set<Permiso> permisos() {
        return EnumSet.copyOf(permisos);
    }

    boolean tiene(Permiso permiso) {
        return permisos.contains(permiso);
    }

    /** Los del cliente pertenecen a una campaña y nunca a otra: son de un candidato. */
    boolean esDeUnaSolaCampana() {
        return this == ASISTENTE_DE_CLIENTE || this == CLIENTE;
    }
}
