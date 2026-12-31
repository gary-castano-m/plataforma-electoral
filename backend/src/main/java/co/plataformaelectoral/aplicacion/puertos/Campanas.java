package co.plataformaelectoral.aplicacion.puertos;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

import co.plataformaelectoral.dominio.Campana;

/** Puerto de salida: lo que la aplicación necesita de donde se guarden las campañas. */
public interface Campanas {

    void guardar(Campana campana);

    void actualizarEstado(Campana campana);

    /** El nombre, el candidato, el territorio, el aval y el color. */
    void actualizarFicha(Campana campana);

    Optional<Campana> buscar(UUID id);

    /** Igual que buscar, pero nadie puede cambiarle el estado hasta que termine la operación en curso. */
    Optional<Campana> buscarParaEscribirEnElla(UUID id);

    /** Igual que buscar, pero espera a que terminen las escrituras en curso y detiene las nuevas. */
    Optional<Campana> buscarParaCambiarEstado(UUID id);

    List<Campana> listar();

    /** Si las dos aspiran al mismo cargo en el mismo territorio. A una sin cargo no se le puede saber: da falso. */
    boolean compiten(UUID unaId, UUID otraId);
}
