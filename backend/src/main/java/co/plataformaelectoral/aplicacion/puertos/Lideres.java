package co.plataformaelectoral.aplicacion.puertos;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

import co.plataformaelectoral.aplicacion.LiderEncontrado;
import co.plataformaelectoral.dominio.CodigoLider;
import co.plataformaelectoral.dominio.Lider;

/** Puerto de salida. Toda búsqueda pide la campaña, para que una no pueda ver los líderes de otra. */
public interface Lideres {

    void guardar(Lider lider);

    void actualizarGrupo(Lider lider);

    /** Cédula, celular y apodo. */
    void actualizarDatos(Lider lider);

    /** Uno que nadie tiene. */
    CodigoLider siguienteCodigo();

    Optional<Lider> buscar(UUID campanaId, UUID id);

    List<Lider> listar(UUID campanaId);

    /**
     * Los que coinciden, primero por cédula, luego por celular y luego por nombre. Lo que no se sepa va {@code null}.
     *
     * @param campanaId {@code null} para buscar en todas; eso es solo para quien administra
     */
    List<LiderEncontrado> buscarEnElDirectorio(UUID campanaId, String cedula, String celular, String nombre);
}
