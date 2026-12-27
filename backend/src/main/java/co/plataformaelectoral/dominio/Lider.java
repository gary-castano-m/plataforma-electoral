package co.plataformaelectoral.dominio;

import java.time.Instant;
import java.util.UUID;

/**
 * Quien consigue los apoyos. Un sublíder es un líder que trabaja para otro, y puede tener a su vez los suyos:
 * forman un árbol sin límite de niveles. El padre se fija al crearlo, así que no puede haber círculos.
 *
 * @param cedula       opcional: sirve para saber si es la misma persona que un líder de otra campaña
 * @param liderPadreId el líder al que pertenece, o {@code null} si no depende de nadie
 * @param grupoId      el grupo que lo encabeza, o {@code null}. Un sublíder no lo lleva: está en el de su líder
 */
public record Lider(UUID id, UUID campanaId, String nombre, Cedula cedula, UUID liderPadreId, UUID grupoId, Instant creadoEn) {

    public static Lider nuevo(UUID campanaId, String nombre, Instant ahora) {
        return new Lider(UUID.randomUUID(), campanaId, Textos.nombreObligatorio(nombre, "del líder"), null, null, null, ahora);
    }

    public Lider nuevoSublider(String nombre, Instant ahora) {
        return new Lider(UUID.randomUUID(), campanaId, Textos.nombreObligatorio(nombre, "del sublíder"), null, id, null, ahora);
    }

    /** @param numero vacío o {@code null} para borrarla */
    public Lider conCedula(String numero) {
        Cedula nueva = Textos.opcional(numero) == null ? null : Cedula.de(numero);
        return new Lider(id, campanaId, nombre, nueva, liderPadreId, grupoId, creadoEn);
    }

    /** @param grupo {@code null} para sacarlo del grupo en el que esté */
    public Lider enGrupo(Grupo grupo) {
        if (esSublider()) {
            throw ReglaIncumplida.conflicto("Un sublíder entra al grupo con su líder: agrega al líder.");
        }
        return new Lider(id, campanaId, nombre, cedula, null, grupo == null ? null : grupo.id(), creadoEn);
    }

    public boolean esSublider() {
        return liderPadreId != null;
    }
}
