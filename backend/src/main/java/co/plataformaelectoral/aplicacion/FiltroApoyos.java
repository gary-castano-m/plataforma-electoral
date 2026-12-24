package co.plataformaelectoral.aplicacion;

import java.util.UUID;

import co.plataformaelectoral.dominio.EstadoApoyo;

/**
 * @param liderId {@code null} para todos los líderes
 * @param estado  {@code null} para todos los estados
 * @param pagina  la primera es la 0
 */
public record FiltroApoyos(UUID liderId, EstadoApoyo estado, int pagina, int tamano) {
}
