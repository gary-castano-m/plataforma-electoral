package co.plataformaelectoral.aplicacion;

import java.util.UUID;

/**
 * @param propio        lo que entregó directamente
 * @param conSublideres lo propio más lo de todos los que tiene por debajo, en cualquier nivel
 */
public record ResumenLider(UUID liderId, String nombre, UUID liderPadreId, Totales propio, Totales conSublideres) {
}
