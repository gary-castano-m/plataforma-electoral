package co.plataformaelectoral.aplicacion.puertos;

import java.util.List;
import java.util.UUID;

import co.plataformaelectoral.aplicacion.Actividad;

/** Puerto de salida: el libro de quién hizo qué. */
public interface Actividades {

    void anotar(UUID usuarioId, Actividad actividad);

    /** Las más recientes primero. */
    List<Actividad> listar(UUID usuarioId, int pagina, int tamano);
}
