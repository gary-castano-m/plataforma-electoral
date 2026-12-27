package co.plataformaelectoral.dominio;

import java.time.Instant;
import java.util.UUID;

/**
 * La campaña de un candidato. Todo lo demás pertenece a una sola campaña.
 *
 * @param candidato  {@code null} si se creó solo con un nombre
 * @param territorio {@code null} mientras no se haya dicho a qué cargo aspira
 * @param aval       {@code null} mientras no se sepa quién lo respalda
 * @param color      el de la interfaz, si no es el del partido
 */
public record Campana(
        UUID id, String nombre, EstadoCampana estado, String candidato, Territorio territorio, Aval aval, String color,
        Instant creadaEn) {

    public static Campana nueva(String nombre, Instant ahora) {
        return new Campana(UUID.randomUUID(), Textos.nombreObligatorio(nombre, "de la campaña"), EstadoCampana.ACTIVA,
                null, null, null, null, ahora);
    }

    public static Campana nueva(Ficha ficha, Instant ahora) {
        return nueva(nombreSegun(ficha), ahora).con(ficha);
    }

    public Campana cambiarEstado(EstadoCampana nuevo) {
        if (estado == EstadoCampana.CERRADA && nuevo != EstadoCampana.CERRADA) {
            throw ReglaIncumplida.conflicto("La campaña está cerrada y no se puede volver a abrir.");
        }
        return new Campana(id, nombre, nuevo, candidato, territorio, aval, color, creadaEn);
    }

    public Campana aspirarA(Territorio nuevo) {
        exigirActiva();
        return candidato == null
                ? new Campana(id, nombre, estado, null, nuevo, aval, color, creadaEn)
                : con(new Ficha(candidato, nuevo, aval, color));
    }

    /** El nombre sale de la ficha, así que cambia con ella. */
    public Campana con(Ficha ficha) {
        exigirActiva();
        return new Campana(id, nombreSegun(ficha), estado, ficha.candidato(), ficha.territorio(), ficha.aval(),
                ficha.color(), creadaEn);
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

    private static String nombreSegun(Ficha ficha) {
        return Textos.nombreObligatorio(ficha.territorio().nombreDeCampana(ficha.candidato()), "de la campaña");
    }
}
