package co.plataformaelectoral.aplicacion.puertos;

import java.time.Instant;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

import co.plataformaelectoral.dominio.Usuario;

/** Puerto de salida: donde se guardan los usuarios y su contraseña cifrada. */
public interface Usuarios {

    /**
     * Lo que se necesita para decidir si alguien entra.
     *
     * @param fallos         contraseñas equivocadas seguidas
     * @param bloqueadoHasta {@code null} si no hay que esperar
     */
    record Credencial(Usuario usuario, String claveCifrada, int fallos, Instant bloqueadoHasta) {
    }

    void guardar(Usuario usuario, String claveCifrada);

    /** Todo menos la contraseña. */
    void actualizar(Usuario usuario);

    /** También le quita el bloqueo. */
    void cambiarClave(Usuario usuario, String claveCifrada);

    Optional<Usuario> buscar(UUID id);

    /** Nadie más puede intentar entrar con ese usuario hasta que termine la operación: así se cuentan bien los fallos. */
    Optional<Credencial> buscarParaEntrar(String usuario);

    /** Lo mismo, cuando ya se sabe quién es. */
    Optional<Credencial> buscarParaCambiarClave(UUID id);

    Optional<Usuario> administrador();

    List<Usuario> listar();

    void anotarFallo(UUID id, int fallos, Instant bloqueadoHasta);

    void anotarEntrada(UUID id, Instant cuando);
}
