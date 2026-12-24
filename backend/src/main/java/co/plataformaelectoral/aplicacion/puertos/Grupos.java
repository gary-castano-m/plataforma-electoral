package co.plataformaelectoral.aplicacion.puertos;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

import co.plataformaelectoral.dominio.Grupo;

/** Puerto de salida. Toda búsqueda pide la campaña, para que una no pueda ver los grupos de otra. */
public interface Grupos {

    /** Falla con un conflicto si la campaña ya tiene un grupo con ese nombre. */
    void guardar(Grupo grupo);

    Optional<Grupo> buscar(UUID campanaId, UUID id);

    List<Grupo> listar(UUID campanaId);
}
