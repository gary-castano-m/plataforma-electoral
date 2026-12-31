package co.plataformaelectoral.aplicacion;

import java.util.UUID;

import co.plataformaelectoral.dominio.Procedencia;

/**
 * Un archivo idéntico a otro que el mismo líder ya había entregado. No se lee, así que sus registros no están
 * entre los entregados: hay que nombrarlo aparte para que nadie crea que se perdió.
 *
 * @param registros cuántos tenía el original; 0 si no se ha leído o no traía
 */
public record ArchivoRepetido(UUID liderId, String lider, Procedencia archivo, Procedencia original, long registros) {

    String explicacion() {
        return "%s: el archivo del %s es idéntico al del %s, así que no se leyó otra vez.%s".formatted(
                lider, Lugar.conFecha(archivo), Lugar.conFecha(original),
                registros == 0 ? "" : " Traía los mismos " + registros + " registros.");
    }
}
