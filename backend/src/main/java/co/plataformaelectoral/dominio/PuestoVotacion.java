package co.plataformaelectoral.dominio;

import java.math.BigDecimal;

/**
 * Un puesto de la lista que publica la Registraduría. Lo que la fuente no trae va {@code null}.
 *
 * @param municipio              como lo escribe el DANE: "SANTA CRUZ DE MOMPOX"
 * @param municipioRegistraduria como sale en la consulta: "MOMPOS"
 * @param porComprobar           lo que no es seguro, por ejemplo "El nombre puede venir cortado"
 */
public record PuestoVotacion(
        String codigoDane, String municipio, String municipioRegistraduria, String zona, String codigo, String nombre,
        String localidad, String direccion, BigDecimal latitud, BigDecimal longitud, String porComprobar) {
}
