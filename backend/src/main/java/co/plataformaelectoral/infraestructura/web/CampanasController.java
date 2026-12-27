package co.plataformaelectoral.infraestructura.web;

import java.util.List;
import java.util.UUID;

import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

import co.plataformaelectoral.aplicacion.GestionCampanas;
import co.plataformaelectoral.dominio.Campana;
import co.plataformaelectoral.dominio.EstadoCampana;
import co.plataformaelectoral.dominio.Territorio;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.media.Schema;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

@RestController
@RequestMapping("/api/campanas")
@Tag(name = "1. Campañas")
class CampanasController {

    record NuevaCampana(@Schema(example = "Campaña de prueba") String nombre) {
    }

    record CambioDeEstado(@NotNull EstadoCampana estado) {
    }

    record NuevoTerritorio(
            @NotNull Territorio.Cargo cargo,
            @Size(max = 200) @Schema(example = "Bolívar") String departamento,
            @Size(max = 200) @Schema(nullable = true, example = "Cartagena",
                    description = "Para edil, concejo y alcaldía") String municipio,
            @Size(max = 200) @Schema(nullable = true, example = "De la Virgen y Turística",
                    description = "Solo para edil") String localidad) {
    }

    private final GestionCampanas campanas;

    CampanasController(GestionCampanas campanas) {
        this.campanas = campanas;
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    @Operation(summary = "Crear una campaña")
    Campana crear(@RequestBody NuevaCampana datos) {
        return campanas.crear(datos.nombre());
    }

    @GetMapping
    @Operation(summary = "Ver las campañas")
    List<Campana> listar() {
        return campanas.listar();
    }

    @PutMapping("/{campanaId}/territorio")
    @Operation(summary = "Decir a qué cargo aspira y dónde. Quien vote fuera de ahí no cuenta")
    Campana definirTerritorio(@PathVariable UUID campanaId, @Valid @RequestBody NuevoTerritorio datos) {
        return campanas.definirTerritorio(campanaId, Territorio.de(
                datos.cargo(), datos.departamento(), datos.municipio(), datos.localidad()));
    }

    @PutMapping("/{campanaId}/estado")
    @Operation(summary = "Activar, suspender o cerrar una campaña")
    Campana cambiarEstado(@PathVariable UUID campanaId, @Valid @RequestBody CambioDeEstado datos) {
        return campanas.cambiarEstado(campanaId, datos.estado());
    }
}
