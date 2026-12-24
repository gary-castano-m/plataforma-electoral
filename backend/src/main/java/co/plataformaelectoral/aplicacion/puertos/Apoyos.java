package co.plataformaelectoral.aplicacion.puertos;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

import co.plataformaelectoral.aplicacion.ApoyoConsultado;
import co.plataformaelectoral.aplicacion.FiltroApoyos;
import co.plataformaelectoral.aplicacion.ResumenLider;
import co.plataformaelectoral.dominio.Apoyo;

/** Puerto de salida. Toda búsqueda pide la campaña, para que una no pueda ver los apoyos de otra. */
public interface Apoyos {

    /** Falla con un conflicto si el líder ya tiene confirmada esa cédula. */
    void guardar(Apoyo apoyo);

    /** Guarda el resultado de una revisión. Falla con un conflicto si otra persona lo revisó primero. */
    void guardarRevision(Apoyo apoyo);

    Optional<Apoyo> buscar(UUID campanaId, UUID id);

    List<ApoyoConsultado> listar(UUID campanaId, FiltroApoyos filtro);

    List<ResumenLider> resumirPorLider(UUID campanaId);
}
