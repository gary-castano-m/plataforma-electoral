package co.plataformaelectoral.aplicacion;

import java.time.Clock;
import java.util.List;
import java.util.UUID;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import co.plataformaelectoral.aplicacion.puertos.Alertas;
import co.plataformaelectoral.dominio.ReglaIncumplida;

/** Solo para quien administra la plataforma: compara campañas entre sí. */
@Service
@Transactional
public class GestionAlertas {

    private final Alertas alertas;
    private final Clock reloj;

    public GestionAlertas(Alertas alertas, Clock reloj) {
        this.alertas = alertas;
        this.reloj = reloj;
    }

    @Transactional(readOnly = true)
    public List<AlertaEntreRivales> listar(boolean tambienAtendidas) {
        return alertas.listar(tambienAtendidas);
    }

    /** Deja de salir, salvo que después empeore. */
    public AlertaEntreRivales atender(UUID unLiderId, UUID otroLiderId, String nota) {
        alertas.atender(buscar(unLiderId, otroLiderId), nota == null || nota.isBlank() ? null : nota.strip(),
                reloj.instant());
        return buscar(unLiderId, otroLiderId);
    }

    @Transactional(readOnly = true)
    public List<PersonaEnComun> personas(UUID unLiderId, UUID otroLiderId) {
        buscar(unLiderId, otroLiderId);
        return alertas.personas(unLiderId, otroLiderId);
    }

    private AlertaEntreRivales buscar(UUID unLiderId, UUID otroLiderId) {
        return alertas.buscar(unLiderId, otroLiderId)
                .orElseThrow(() -> ReglaIncumplida.noEncontrado("No existe esa alerta."));
    }
}
