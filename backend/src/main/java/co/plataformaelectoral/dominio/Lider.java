package co.plataformaelectoral.dominio;

import java.time.Instant;
import java.util.UUID;

/**
 * El lugar que ocupa alguien en una campaña: consigue los apoyos. Un sublíder es un líder que trabaja para otro, y
 * puede tener a su vez los suyos: forman un árbol sin límite de niveles. El padre se fija al crearlo, así que no puede
 * haber círculos.
 *
 * @param codigo       quién es. La misma persona tiene el mismo código en todas las campañas
 * @param codigoPropio el que recibió al registrarse; lo recupera si lo unieron por error a otra persona
 * @param cedula       opcional, igual que el celular y el apodo: ayudan a reconocerlo
 * @param liderPadreId el líder al que pertenece, o {@code null} si no depende de nadie
 * @param grupoId      el grupo que lo encabeza, o {@code null}. Un sublíder no lo lleva: está en el de su líder
 */
public record Lider(
        UUID id, UUID campanaId, CodigoLider codigo, CodigoLider codigoPropio, String nombre, Cedula cedula,
        String celular, String apodo, UUID liderPadreId, UUID grupoId, Instant creadoEn) {

    public static Lider nuevo(UUID campanaId, String nombre, CodigoLider codigo, Instant ahora) {
        return new Lider(UUID.randomUUID(), campanaId, codigo, codigo,
                Textos.nombreObligatorio(nombre, "del líder"), null, null, null, null, null, ahora);
    }

    public Lider nuevoSublider(String nombre, CodigoLider codigo, Instant ahora) {
        return new Lider(UUID.randomUUID(), campanaId, codigo, codigo,
                Textos.nombreObligatorio(nombre, "del sublíder"), null, null, null, id, null, ahora);
    }

    /** @param numero vacío o {@code null} para borrarla */
    public Lider conCedula(String numero) {
        Cedula nueva = Textos.opcional(numero) == null ? null : Cedula.de(numero);
        return new Lider(id, campanaId, codigo, codigoPropio, nombre, nueva, celular, apodo, liderPadreId, grupoId, creadoEn);
    }

    /** Vacío o {@code null} borra el dato. */
    public Lider conContacto(String celular, String apodo) {
        return new Lider(id, campanaId, codigo, codigoPropio, nombre, cedula, Celular.digitado(celular),
                Textos.opcional(apodo), liderPadreId, grupoId, creadoEn);
    }

    /**
     * La misma persona en otra campaña, con el mismo código.
     *
     * @param padreId el lugar de su líder en esa campaña, o {@code null}. El grupo no va: es de cada campaña
     */
    public Lider para(UUID otraCampanaId, UUID padreId, CodigoLider propio, Instant ahora) {
        return new Lider(UUID.randomUUID(), otraCampanaId, codigo, propio, nombre, cedula, celular, apodo, padreId, null, ahora);
    }

    /** Es la persona que ya tiene ese código. */
    public Lider conCodigo(CodigoLider otro) {
        return new Lider(id, campanaId, otro, codigoPropio, nombre, cedula, celular, apodo, liderPadreId, grupoId, creadoEn);
    }

    /** @param grupo {@code null} para sacarlo del grupo en el que esté */
    public Lider enGrupo(Grupo grupo) {
        if (esSublider()) {
            throw ReglaIncumplida.conflicto("Un sublíder entra al grupo con su líder: agrega al líder.");
        }
        return new Lider(id, campanaId, codigo, codigoPropio, nombre, cedula, celular, apodo, null,
                grupo == null ? null : grupo.id(), creadoEn);
    }

    public boolean esSublider() {
        return liderPadreId != null;
    }
}
