package co.plataformaelectoral.aplicacion;

import java.util.UUID;

/**
 * @param propio        lo que entregó directamente
 * @param conSublideres lo propio más lo de sus sublíderes; en un sublíder es igual a lo propio
 */
public record ResumenLider(UUID liderId, String nombre, UUID liderPadreId, Totales propio, Totales conSublideres) {
}
