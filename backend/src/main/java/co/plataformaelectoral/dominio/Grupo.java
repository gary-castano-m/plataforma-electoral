package co.plataformaelectoral.dominio;

import java.time.Instant;
import java.util.UUID;

/** Un nombre que encabeza a varios líderes, como "Nueva Generación". No es una persona y no entrega apoyos. */
public record Grupo(UUID id, UUID campanaId, String nombre, Instant creadoEn) {

    public static Grupo nuevo(UUID campanaId, String nombre, Instant ahora) {
        return new Grupo(UUID.randomUUID(), campanaId, Textos.nombreObligatorio(nombre, "del grupo"), ahora);
    }
}
