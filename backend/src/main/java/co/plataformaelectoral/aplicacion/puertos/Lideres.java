package co.plataformaelectoral.aplicacion.puertos;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

import co.plataformaelectoral.dominio.Lider;

/** Puerto de salida. Toda búsqueda pide la campaña, para que una no pueda ver los líderes de otra. */
public interface Lideres {

    void guardar(Lider lider);

    void actualizarGrupo(Lider lider);

    void actualizarCedula(Lider lider);

    Optional<Lider> buscar(UUID campanaId, UUID id);

    List<Lider> listar(UUID campanaId);
}
