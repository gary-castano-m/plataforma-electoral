package co.plataformaelectoral.aplicacion.puertos;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

import co.plataformaelectoral.aplicacion.LiderEnDosCampanas;
import co.plataformaelectoral.dominio.Lider;

/**
 * Puerto de salida. Toda búsqueda pide la campaña, para que una no pueda ver los líderes de otra.
 * La única excepción es {@link #enDosCampanas()}, que es para quien administra.
 */
public interface Lideres {

    void guardar(Lider lider);

    void actualizarGrupo(Lider lider);

    void actualizarCedula(Lider lider);

    Optional<Lider> buscar(UUID campanaId, UUID id);

    List<Lider> listar(UUID campanaId);

    /** Los que tienen registros en dos campañas para la misma elección. Los seguros van primero. */
    List<LiderEnDosCampanas> enDosCampanas();
}
