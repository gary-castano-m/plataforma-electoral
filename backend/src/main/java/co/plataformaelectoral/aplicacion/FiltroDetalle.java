package co.plataformaelectoral.aplicacion;

import java.util.List;
import java.util.Set;
import java.util.UUID;

/**
 * De quién y qué sale en el detallado. Lo demás sale en resumen. Los totales no dependen de esto.
 *
 * <p>Cada rama se dice por quien la encabeza: la campaña, un grupo, un líder o un sublíder. Lo que se diga de alguien vale
 * para toda su gente, salvo que de alguno de adentro se diga otra cosa.
 *
 * @param con            las ramas que se detallan
 * @param sin            las que van en resumen aunque estén dentro de una de las anteriores
 * @param todosUnoPorUno si los que cuentan también van cédula por cédula. Si no, van por puesto, con su cantidad: por esos
 *                       nadie pregunta
 * @param situacion      solo los que quedaron así, cédula por cédula, o {@code null} para todos
 */
public record FiltroDetalle(Set<UUID> con, Set<UUID> sin, boolean todosUnoPorUno, Situacion situacion) {

    static final FiltroDetalle NINGUNO = new FiltroDetalle(Set.of(), Set.of(), false, null);

    /** @param haciaArriba él, los que tiene por encima, su grupo y la campaña, en ese orden: decide el más cercano */
    boolean abre(List<UUID> haciaArriba) {
        return haciaArriba.stream()
                .filter(id -> con.contains(id) || sin.contains(id))
                .findFirst()
                .filter(id -> !sin.contains(id))
                .isPresent();
    }

    boolean unoPorUno(Situacion otra) {
        return situacion == null ? todosUnoPorUno || !otra.cuenta() : situacion == otra;
    }

    boolean porPuesto(Situacion otra) {
        return situacion == null && !unoPorUno(otra);
    }
}
