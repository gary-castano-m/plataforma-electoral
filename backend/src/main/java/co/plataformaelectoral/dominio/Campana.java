package co.plataformaelectoral.dominio;

import java.time.Instant;
import java.util.UUID;

/** La campaña de un candidato. Todo lo demás pertenece a una sola campaña. */
public record Campana(UUID id, String nombre, EstadoCampana estado, Instant creadaEn) {

    public static Campana nueva(String nombre, Instant ahora) {
        return new Campana(
                UUID.randomUUID(), Textos.nombreObligatorio(nombre, "de la campaña"), EstadoCampana.ACTIVA, ahora);
    }

    public Campana cambiarEstado(EstadoCampana nuevo) {
        if (estado == EstadoCampana.CERRADA && nuevo != EstadoCampana.CERRADA) {
            throw ReglaIncumplida.conflicto("La campaña está cerrada y no se puede volver a abrir.");
        }
        return new Campana(id, nombre, nuevo, creadaEn);
    }

    public void exigirActiva() {
        if (estado != EstadoCampana.ACTIVA) {
            throw ReglaIncumplida.conflicto(
                    "La campaña está " + estado.name().toLowerCase() + ": se puede consultar, pero no recibe cambios.");
        }
    }
}
