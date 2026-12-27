package co.plataformaelectoral.infraestructura.archivos;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.util.UUID;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

import co.plataformaelectoral.aplicacion.puertos.Almacen;

/**
 * El almacén de desarrollo: una carpeta del PC, con una subcarpeta por campaña. El nombre que traía el archivo
 * nunca se usa en la ruta, así que nadie puede escribir fuera de ella con un nombre como "../../otro".
 */
@Component
class AlmacenEnDisco implements Almacen {

    private final Path carpeta;

    AlmacenEnDisco(@Value("${plataforma.documentos.carpeta}") Path carpeta) {
        this.carpeta = carpeta.toAbsolutePath();
    }

    @Override
    public void guardar(UUID campanaId, String huella, byte[] contenido) {
        Path destino = ruta(campanaId, huella);
        if (Files.exists(destino)) {
            return;
        }
        try {
            Files.createDirectories(destino.getParent());
            // Primero con otro nombre: si se va la luz a la mitad, no queda un archivo incompleto que parezca bueno.
            Path provisional = Files.createTempFile(destino.getParent(), "subiendo-", null);
            try {
                Files.write(provisional, contenido);
                Files.move(provisional, destino, StandardCopyOption.REPLACE_EXISTING);
            } finally {
                Files.deleteIfExists(provisional);
            }
        } catch (IOException e) {
            throw new UncheckedIOException("No se pudo guardar el archivo", e);
        }
    }

    @Override
    public byte[] leer(UUID campanaId, String huella) {
        try {
            return Files.readAllBytes(ruta(campanaId, huella));
        } catch (IOException e) {
            throw new UncheckedIOException("No se pudo leer el archivo", e);
        }
    }

    private Path ruta(UUID campanaId, String huella) {
        return carpeta.resolve(campanaId.toString()).resolve(huella);
    }
}
