package co.plataformaelectoral.aplicacion.puertos;

import java.util.UUID;

/**
 * Puerto de salida para el contenido de los archivos. En desarrollo es una carpeta; en la nube será Cloud Storage.
 * Cada campaña tiene su propio espacio, y dentro de él un contenido se guarda una sola vez, con su huella de nombre.
 */
public interface Almacen {

    void guardar(UUID campanaId, String huella, byte[] contenido);

    byte[] leer(UUID campanaId, String huella);
}
