package co.plataformaelectoral.aplicacion;

import java.util.UUID;

/**
 * Lo que trajo un líder directamente, sin sumar lo de sus sublíderes.
 *
 * @param cuentan   confirmados sin los repetidos: cada persona suma una sola vez en la campaña
 * @param repetidos confirmados que otro líder trajo primero
 */
public record ResumenLider(
        UUID liderId, String nombre, UUID liderPadreId, long cuentan, long repetidos, long porRevisar, long descartados) {
}
