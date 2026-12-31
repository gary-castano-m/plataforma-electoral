package co.plataformaelectoral.infraestructura.web;

import java.nio.charset.StandardCharsets;
import java.util.UUID;

import org.springframework.http.ContentDisposition;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import co.plataformaelectoral.aplicacion.GestionReportes;
import co.plataformaelectoral.dominio.Permiso;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.tags.Tag;

@RestController
@RequestMapping("/api/campanas/{campanaId}")
@Tag(name = "3. Apoyos")
class ReportesController {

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
        GestionReportes.Pdf pdf = reportes.porLider(campanaId, liderId, conSublideres, grupoId);
        return ResponseEntity.ok()
                .contentType(MediaType.APPLICATION_PDF)
                .header(HttpHeaders.CONTENT_DISPOSITION,
                        ContentDisposition.inline().filename(pdf.nombre(), StandardCharsets.UTF_8).build().toString())
                // Se vuelve a hacer cada vez: una copia guardada mostraría totales viejos.
                .header(HttpHeaders.CACHE_CONTROL, "no-store")
                .body(pdf.contenido());
    }
}
