package co.plataformaelectoral.aplicacion;

import java.time.Instant;
import java.util.UUID;

/**
 * Algo que hizo un usuario.
 *
 * @param campanaId {@code null} si no fue dentro de una campaña
 * @param campana   el nombre que tiene hoy, solo al consultar
 * @param ruta      la dirección que pidió, para encontrar qué tocó
 */
public record Actividad(String accion, UUID campanaId, String campana, String ruta, Instant ocurrioEn) {
}
