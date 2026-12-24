package co.plataformaelectoral.dominio;

import java.time.Instant;
import java.util.UUID;

/**
 * Quien consigue los apoyos. Un sublíder es un líder que trabaja para otro, y puede tener a su vez los suyos:
 * forman un árbol sin límite de niveles. El padre se fija al crearlo, así que no puede haber círculos.
 *
 * @param liderPadreId el líder al que pertenece, o {@code null} si no depende de nadie
 */
public record Lider(UUID id, UUID campanaId, String nombre, UUID liderPadreId, Instant creadoEn) {

    public static Lider nuevo(UUID campanaId, String nombre, Instant ahora) {
        return new Lider(UUID.randomUUID(), campanaId, Textos.nombreObligatorio(nombre, "del líder"), null, ahora);
    }

    public Lider nuevoSublider(String nombre, Instant ahora) {
        return new Lider(UUID.randomUUID(), campanaId, Textos.nombreObligatorio(nombre, "del sublíder"), id, ahora);
    }

    public boolean esSublider() {
        return liderPadreId != null;
    }
}
