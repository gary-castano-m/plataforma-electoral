package co.plataformaelectoral.aplicacion;

import java.util.UUID;

/**
 * @param lideres    cuántos líderes encabeza
 * @param sublideres cuántos tienen esos líderes por debajo, en cualquier nivel
 * @param totales    lo que entregaron todos ellos
 */
public record ResumenGrupo(UUID grupoId, String nombre, long lideres, long sublideres, Totales totales) {
}
