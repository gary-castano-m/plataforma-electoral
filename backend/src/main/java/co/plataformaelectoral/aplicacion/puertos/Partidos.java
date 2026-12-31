package co.plataformaelectoral.aplicacion.puertos;

import java.util.List;
import java.util.Optional;

import co.plataformaelectoral.dominio.Partido;

/** Puerto de salida: los partidos que se pueden escoger. */
public interface Partidos {

    /** Los que hoy pueden avalar. */
    List<Partido> vigentes();

    /** Sirve también para uno que ya no puede avalar: las campañas que lo tenían lo conservan. */
    Optional<Partido> buscar(String codigo);
}
