package co.plataformaelectoral.infraestructura.web;

import java.nio.charset.StandardCharsets;
import java.util.Set;
import java.util.UUID;

import org.springdoc.core.annotations.ParameterObject;
import org.springframework.http.ContentDisposition;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import co.plataformaelectoral.aplicacion.FiltroDetalle;
import co.plataformaelectoral.aplicacion.GestionReportes;
import co.plataformaelectoral.aplicacion.Situacion;
import co.plataformaelectoral.dominio.Permiso;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.tags.Tag;

@RestController
@RequestMapping("/api/campanas/{campanaId}")
@Tag(name = "3. Apoyos")
class ReportesController {

    record QueDetallar(
            @Parameter(description = "Ramas que se detallan: el id de la campaña, un grupo, un líder o un sublíder. "
                    + "Sin ninguna, todo va en resumen")
            Set<UUID> con,
            @Parameter(description = "Ramas de adentro que van en resumen") Set<UUID> sin,
            @Parameter(description = "true: los que cuentan también van uno por uno, y no por puesto") Boolean todosUnoPorUno,
            @Parameter(description = "Solo los que quedaron así, uno por uno") Situacion situacion) {

        FiltroDetalle filtro() {
            return new FiltroDetalle(
                    con == null ? Set.of() : con, sin == null ? Set.of() : sin, Boolean.TRUE.equals(todosUnoPorUno), situacion);
        }
    }

    private final GestionReportes reportes;

    ReportesController(GestionReportes reportes) {
        this.reportes = reportes;
    }

    @GetMapping("/reporte")
    @Exige(value = Permiso.VER, anota = "Sacó un reporte")
    @Operation(summary = "Sacar en PDF los totales por líder y el motivo de cada resta, de la campaña, un líder o un grupo")
    ResponseEntity<byte[]> porLider(
            @PathVariable UUID campanaId,
            @RequestParam(required = false) UUID liderId,
            @Parameter(description = "true: también los de todos los que ese líder tiene por debajo")
            @RequestParam(defaultValue = "false") boolean conSublideres,
            @RequestParam(required = false) UUID grupoId) {
        return respuesta(reportes.porLider(campanaId, liderId, conSublideres, grupoId));
    }

    // Los detallados no son para el candidato: llevan nombres y cédulas, y un PDF se reenvía fácil. De quién es va en la ruta,
    // y no en un filtro, para que quede en la actividad.

    @GetMapping("/reporte/detallado")
    @Exige(value = Permiso.PROCESAR, anota = "Sacó el detallado de toda la campaña, con nombres y cédulas")
    @Operation(summary = "Sacar en PDF el detalle de cada líder y sublíder de la campaña")
    ResponseEntity<byte[]> detallado(@PathVariable UUID campanaId, @ParameterObject QueDetallar que) {
        return respuesta(reportes.detallado(campanaId, null, null, que.filtro()));
    }

    @GetMapping("/grupos/{grupoId}/reporte/detallado")
    @Exige(value = Permiso.PROCESAR, anota = "Sacó el detallado de un grupo, con nombres y cédulas")
    @Operation(summary = "Sacar en PDF el detalle de cada líder y sublíder de un grupo")
    ResponseEntity<byte[]> detalladoDeGrupo(@PathVariable UUID campanaId, @PathVariable UUID grupoId, @ParameterObject QueDetallar que) {
        return respuesta(reportes.detallado(campanaId, null, grupoId, que.filtro()));
    }

    @GetMapping("/lideres/{liderId}/reporte/detallado")
    @Exige(value = Permiso.PROCESAR, anota = "Sacó el detallado de un líder y su gente, con nombres y cédulas")
    @Operation(summary = "Sacar en PDF el detalle de un líder y de todos los que tiene por debajo")
    ResponseEntity<byte[]> detalladoDeLider(@PathVariable UUID campanaId, @PathVariable UUID liderId, @ParameterObject QueDetallar que) {
        return respuesta(reportes.detallado(campanaId, liderId, null, que.filtro()));
    }

    /** El que se le puede mostrar al líder: solo lo que él entregó, y sin nombrar a los demás. */
    @GetMapping("/lideres/{liderId}/reporte")
    @Exige(value = Permiso.PROCESAR, anota = "Sacó el detalle de un líder, con nombres y cédulas")
    @Operation(summary = "Sacar en PDF lo que entregó un líder: uno por uno lo que no cuenta y, por puesto, lo que sí")
    ResponseEntity<byte[]> deLider(@PathVariable UUID campanaId, @PathVariable UUID liderId) {
        return respuesta(reportes.deLider(campanaId, liderId));
    }

    private static ResponseEntity<byte[]> respuesta(GestionReportes.Pdf pdf) {
        return ResponseEntity.ok()
                .contentType(MediaType.APPLICATION_PDF)
                .header(HttpHeaders.CONTENT_DISPOSITION,
                        ContentDisposition.inline().filename(pdf.nombre(), StandardCharsets.UTF_8).build().toString())
                // Se vuelve a hacer cada vez: una copia guardada mostraría totales viejos.
                .header(HttpHeaders.CACHE_CONTROL, "no-store")
                .body(pdf.contenido());
    }
}
