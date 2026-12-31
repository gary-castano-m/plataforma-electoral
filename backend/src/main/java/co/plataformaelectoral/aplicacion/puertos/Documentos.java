package co.plataformaelectoral.aplicacion.puertos;

import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;

import co.plataformaelectoral.aplicacion.ArchivoRepetido;
import co.plataformaelectoral.aplicacion.DocumentoConsultado;
import co.plataformaelectoral.dominio.Documento;

/** Puerto de salida para las fichas. Toda búsqueda pide la campaña, para que una no pueda ver los de otra. */
public interface Documentos {

    void guardar(Documento documento);

    /** Falla con un conflicto si otra persona lo leyó o lo retiró primero. */
    void guardarLectura(Documento documento);

    /** Falla con un conflicto si otra persona lo retiró primero. */
    void guardarRetiro(Documento documento);

    Optional<DocumentoConsultado> buscar(UUID campanaId, UUID id);

    /** Las fichas vigentes del mismo listado en las otras campañas a las que se asignó. */
    List<Documento> delMismoListado(Documento documento);

    /** @param liderId {@code null} para los de toda la campaña */
    List<DocumentoConsultado> listar(UUID campanaId, UUID liderId, int pagina, int tamano);

    /** Los que no se leen porque el mismo líder ya había entregado ese archivo. Los retirados no salen. */
    List<ArchivoRepetido> repetidos(UUID campanaId, Set<UUID> lideres);
}
