package co.plataformaelectoral.dominio;

import java.time.Instant;
import java.util.UUID;

/**
 * La campaña de un candidato. Todo lo demás pertenece a una sola campaña.
 *
 * @param territorio {@code null} mientras no se haya dicho a qué cargo aspira
 */
public record Campana(UUID id, String nombre, EstadoCampana estado, Territorio territorio, Instant creadaEn) {

    public static Campana nueva(String nombre, Instant ahora) {
        return new Campana(
                UUID.randomUUID(), Textos.nombreObligatorio(nombre, "de la campaña"), EstadoCampana.ACTIVA, null, ahora);
    }

    public Campana cambiarEstado(EstadoCampana nuevo) {
        if (estado == EstadoCampana.CERRADA && nuevo != EstadoCampana.CERRADA) {
            throw ReglaIncumplida.conflicto("La campaña está cerrada y no se puede volver a abrir.");
        }
        return new Campana(id, nombre, nuevo, territorio, creadaEn);
    }

    public Campana aspirarA(Territorio nuevo) {
        exigirActiva();
        return new Campana(id, nombre, estado, nuevo, creadaEn);
    }

    /** Sin territorio no se sabe si alguien que vota en otra parte sirve. */
    public void exigirTerritorio() {
        if (territorio == null) {
            throw ReglaIncumplida.conflicto("Antes de validar, di a qué cargo aspira la campaña y en qué territorio.");
        }
    }

    public void exigirActiva() {
        if (estado != EstadoCampana.ACTIVA) {
            throw ReglaIncumplida.conflicto(
                    "La campaña está " + estado.name().toLowerCase() + ": se puede consultar, pero no recibe cambios.");
        }
    }
}
