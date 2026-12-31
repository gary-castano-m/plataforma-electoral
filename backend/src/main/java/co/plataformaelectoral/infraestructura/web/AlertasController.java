package co.plataformaelectoral.infraestructura.web;

import java.time.Instant;
import java.util.List;
import java.util.UUID;

import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import co.plataformaelectoral.aplicacion.AlertaEntreRivales;
import co.plataformaelectoral.aplicacion.GestionAlertas;
import co.plataformaelectoral.aplicacion.Parecido;
import co.plataformaelectoral.aplicacion.PersonaEnComun;
import co.plataformaelectoral.dominio.Permiso;
import co.plataformaelectoral.dominio.Territorio;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.media.Schema;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Size;

/**
 * Lo que solo ve quien administra la plataforma, porque compara campañas entre sí. Por eso no cuelga de ninguna
 * campaña.
 */
@RestController
@RequestMapping("/api/alertas")
@Tag(name = "7. Alertas internas")
class AlertasController {

    record Atencion(
            @Size(max = 500) @Schema(nullable = true, example = "Hablé con ella: sigue solo con la primera campaña")
            String nota) {
    }

    record AlertaRespuesta(
            AlertaEntreRivales.Tipo tipo, Parecido motivo, Territorio eleccion,
            @Schema(description = "Campañas que no dicen a qué cargo aspiran: puede que no compitan") List<String> faltaCargo,
            AlertaEntreRivales.Aparicion una,
            AlertaEntreRivales.Aparicion otra, long personasEnComun, String explicacion, boolean atendida, String nota,
            Instant atendidaEn) {

        static AlertaRespuesta de(AlertaEntreRivales a) {
            return new AlertaRespuesta(a.tipo(), a.motivo(), a.eleccion(), a.faltaCargo(), a.una(), a.otra(), a.personasEnComun(),
                    a.explicacion(), a.atendida(), a.nota(), a.atendidaEn());
        }
    }

    private final GestionAlertas alertas;

    AlertasController(GestionAlertas alertas) {
        this.alertas = alertas;
    }

    @GetMapping
    @Exige(Permiso.ADMINISTRAR)
    @Operation(summary = "Ver qué líderes y personas comparten dos campañas para la misma elección. No mostrar a los candidatos")
    List<AlertaRespuesta> listar(@RequestParam(defaultValue = "false") boolean tambienAtendidas) {
        return alertas.listar(tambienAtendidas).stream().map(AlertaRespuesta::de).toList();
    }

    @GetMapping("/{unLiderId}/{otroLiderId}/personas")
    @Exige(Permiso.ADMINISTRAR)
    @Operation(summary = "Ver las personas que entregaron los dos líderes de una alerta")
    List<PersonaEnComun> personas(@PathVariable UUID unLiderId, @PathVariable UUID otroLiderId) {
        return alertas.personas(unLiderId, otroLiderId);
    }

    @PostMapping("/{unLiderId}/{otroLiderId}/atencion")
    @Exige(value = Permiso.ADMINISTRAR, anota = "Marcó una alerta como atendida")
    @Operation(summary = "Marcar una alerta como atendida. Vuelve a salir si después empeora")
    AlertaRespuesta atender(
            @PathVariable UUID unLiderId, @PathVariable UUID otroLiderId, @Valid @RequestBody Atencion datos) {
        return AlertaRespuesta.de(alertas.atender(unLiderId, otroLiderId, datos.nota()));
    }
}
