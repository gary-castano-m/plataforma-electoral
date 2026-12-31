package co.plataformaelectoral.infraestructura.web;

import java.time.LocalDate;
import java.util.List;
import java.util.UUID;

import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import co.plataformaelectoral.aplicacion.Calidad;
import co.plataformaelectoral.aplicacion.CalidadDeEntrega;
import co.plataformaelectoral.aplicacion.GestionApoyos;
import co.plataformaelectoral.aplicacion.Medicion;
import co.plataformaelectoral.aplicacion.PorReevaluar;
import co.plataformaelectoral.aplicacion.VotosEnPuesto;
import co.plataformaelectoral.dominio.Permiso;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.media.Schema;
import io.swagger.v3.oas.annotations.tags.Tag;

@RestController
@RequestMapping("/api/campanas/{campanaId}")
@Tag(name = "3. Apoyos")
class CalidadController {

    record Medida(
            @Schema(nullable = true, description = "De 0 a 100. Falta mientras no se pueda saber") Double porcentaje,
            String explicacion) {
    }

    record DeEntrega(LocalDate entregadoEl, Medida calidad) {

        static DeEntrega de(CalidadDeEntrega e) {
            return new DeEntrega(e.entregadoEl(), new Medida(e.calidad().porcentaje(), e.calidad().explicacion()));
        }
    }

    record MedicionRespuesta(
            @Schema(description = "Qué parte de los registros es correcta, voten donde voten") Medida calidad,
            @Schema(description = "Faltan consultas: el número puede cambiar") boolean estimada,
            @Schema(description = "De los correctos, qué parte vota en el territorio de esta campaña") Medida aprovechamiento,
            @Schema(description = "Los que también trajo otro líder. No bajan la calidad") long repetidosConOtros,
            List<DeEntrega> entregas, List<VotosEnPuesto> puestos) {

        static MedicionRespuesta de(Medicion m) {
            Calidad c = m.calidad();
            return new MedicionRespuesta(
                    new Medida(c.porcentaje(), c.explicacion()), c.esEstimada(),
                    new Medida(c.aprovechamiento(), c.explicacionDelAprovechamiento()), c.repetidos(),
                    m.entregas().stream().map(DeEntrega::de).toList(), m.puestos());
        }
    }

    private final GestionApoyos apoyos;

    CalidadController(GestionApoyos apoyos) {
        this.apoyos = apoyos;
    }

    @GetMapping("/calidad")
    @Exige(Permiso.VER)
    @Operation(summary = "Ver qué tan correcto es lo que entregó la campaña, un líder o un grupo, y dónde vota esa gente")
    MedicionRespuesta medir(
            @PathVariable UUID campanaId,
            @RequestParam(required = false) UUID liderId,
            @Parameter(description = "true: también los de todos los que ese líder tiene por debajo")
            @RequestParam(defaultValue = "false") boolean conSublideres,
            @RequestParam(required = false) UUID grupoId) {
        return MedicionRespuesta.de(apoyos.medir(campanaId, liderId, conSublideres, grupoId));
    }

    /** Es una opinión sobre una persona: la ven Gary y sus asistentes, no el candidato ni los suyos. */
    @GetMapping("/por-reevaluar")
    @Exige(Permiso.PROCESAR)
    @Operation(summary = "Ver los líderes y sublíderes con muchas fallas, con el motivo")
    List<PorReevaluar> porReevaluar(@PathVariable UUID campanaId) {
        return apoyos.porReevaluar(campanaId);
    }
}
