package co.plataformaelectoral.aplicacion.puertos;

import java.time.Instant;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

import co.plataformaelectoral.aplicacion.AlertaEntreRivales;
import co.plataformaelectoral.aplicacion.PersonaEnComun;

/** Puerto de salida. Es el único que mira varias campañas a la vez, y solo para quien administra. */
public interface Alertas {

    /** Primero las más graves. */
    List<AlertaEntreRivales> listar(boolean tambienAtendidas);

    Optional<AlertaEntreRivales> buscar(UUID unLiderId, UUID otroLiderId);

    void atender(AlertaEntreRivales alerta, String nota, Instant ahora);

    List<PersonaEnComun> personas(UUID unLiderId, UUID otroLiderId);
}
