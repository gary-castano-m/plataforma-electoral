package co.plataformaelectoral.aplicacion;

import java.util.UUID;

import co.plataformaelectoral.dominio.EstadoApoyo;

/**
 * @param liderId {@code null} para todos los líderes
 * @param conSublideres si además del líder se quieren los de todos los que tiene por debajo
 * @param grupoId {@code null} para no filtrar por grupo; si no, los de sus líderes y sublíderes
 * @param estado  {@code null} para todos los estados
 * @param situacion {@code null} para todas
 * @param zona    {@code null} para no filtrar por dónde votan
 * @param pagina  la primera es la 0
 */
public record FiltroApoyos(UUID liderId, boolean conSublideres, UUID grupoId, EstadoApoyo estado, Situacion situacion, Zona zona,
        int pagina, int tamano) {
}
