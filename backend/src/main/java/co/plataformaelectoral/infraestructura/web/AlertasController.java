package co.plataformaelectoral.infraestructura.web;

import java.util.List;

import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import co.plataformaelectoral.aplicacion.GestionLideres;
import co.plataformaelectoral.aplicacion.LiderEnDosCampanas;
import co.plataformaelectoral.dominio.Territorio;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;

/**
 * Lo que solo ve quien administra la plataforma, porque compara campañas entre sí. Por eso no cuelga de ninguna
 * campaña. Cuando haya usuarios, esta ruta debe quedar cerrada para todos los demás.
 */
@RestController
@RequestMapping("/api/alertas")
@Tag(name = "7. Alertas internas")
class AlertasController {

    record Alerta(
            LiderEnDosCampanas.Certeza certeza, Territorio eleccion, List<LiderEnDosCampanas.Aparicion> apariciones,
            String explicacion) {

        static Alerta de(LiderEnDosCampanas l) {
            return new Alerta(l.certeza(), l.eleccion(), List.of(l.una(), l.otra()), l.explicacion());
        }
    }

    private final GestionLideres lideres;

    AlertasController(GestionLideres lideres) {
        this.lideres = lideres;
    }

    @GetMapping("/lideres-en-dos-campanas")
    @Operation(summary = "Ver los líderes con registros en dos campañas para la misma elección. No mostrar a los candidatos")
    List<Alerta> lideresEnDosCampanas() {
        return lideres.enDosCampanas().stream().map(Alerta::de).toList();
    }
}
