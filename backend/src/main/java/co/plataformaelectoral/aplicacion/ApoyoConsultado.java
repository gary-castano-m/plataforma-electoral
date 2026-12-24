package co.plataformaelectoral.aplicacion;

import co.plataformaelectoral.dominio.Apoyo;

/**
 * @param repetido si otro líder de la campaña trajo antes a la misma persona. No se guarda, se calcula al
 *                 consultar: si se guardara, habría que corregirlo cada vez que cambia el otro apoyo.
 */
public record ApoyoConsultado(Apoyo apoyo, boolean repetido) {
}
