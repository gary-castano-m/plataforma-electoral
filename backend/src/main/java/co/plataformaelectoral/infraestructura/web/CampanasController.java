package co.plataformaelectoral.infraestructura.web;

import java.util.List;
import java.util.UUID;

import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestAttribute;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

import co.plataformaelectoral.aplicacion.GestionCampanas;
import co.plataformaelectoral.dominio.Aval;
import co.plataformaelectoral.dominio.Campana;
import co.plataformaelectoral.dominio.EstadoCampana;
import co.plataformaelectoral.dominio.Ficha;
import co.plataformaelectoral.dominio.Permiso;
import co.plataformaelectoral.dominio.Territorio;
import co.plataformaelectoral.dominio.Usuario;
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

    record NuevaCampana(
            @Schema(nullable = true, example = "Campaña de prueba", description = "Solo si no hay ficha") String nombre,
            @Valid @Schema(nullable = true, description = "Con ella, el nombre sale solo: Edil - Eva Gil")
            DatosDeFicha ficha) {
    }

    record DatosDeFicha(
            @Schema(example = "Eva Gil") String candidato,
            @NotNull @Valid NuevoTerritorio territorio,
            @Valid @Schema(nullable = true, description = "Vacío si todavía no se sabe") NuevoAval aval,
            @Schema(nullable = true, example = "#1F4E79", description = "Solo si no se quiere el del partido")
            String color) {
    }

    record NuevoAval(
            @NotNull Aval.Tipo tipo,
            @Schema(nullable = true, example = "ALIANZA_VERDE", description = "Si es de un partido") String partido,
            @Schema(nullable = true, description = "El nombre de la coalición o del grupo que recoge firmas")
            String agrupacion) {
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
    @Exige(value = Permiso.ADMINISTRAR, anota = "Creó una campaña")
    @Operation(summary = "Crear una campaña")
    Campana crear(@Valid @RequestBody NuevaCampana datos) {
        return datos.ficha() == null ? campanas.crear(datos.nombre()) : campanas.crear(leer(datos.ficha()));
    }

    @GetMapping
    @Exige(Permiso.VER)
    @Operation(summary = "Ver las campañas a las que llega tu usuario")
    List<Campana> listar(@RequestAttribute(Porteria.QUIEN) Usuario quien) {
        return campanas.listarPara(quien);
    }

    @PutMapping("/{campanaId}/territorio")
    @Exige(value = Permiso.ADMINISTRAR, anota = "Cambió el territorio de la campaña")
    @Operation(summary = "Decir a qué cargo aspira y dónde. Quien vote fuera de ahí no cuenta")
    Campana definirTerritorio(@PathVariable UUID campanaId, @Valid @RequestBody NuevoTerritorio datos) {
        return campanas.definirTerritorio(campanaId, leer(datos));
    }

    @PutMapping("/{campanaId}/ficha")
    @Exige(value = Permiso.ADMINISTRAR, anota = "Cambió la ficha del candidato")
    @Operation(summary = "Cambiar el candidato, el cargo, el territorio, el aval y el color. El nombre cambia con ellos")
    Campana cambiarFicha(@PathVariable UUID campanaId, @Valid @RequestBody DatosDeFicha datos) {
        return campanas.cambiarFicha(campanaId, leer(datos));
    }

    @PutMapping("/{campanaId}/estado")
    @Exige(value = Permiso.ADMINISTRAR, anota = "Cambió el estado de la campaña")
    @Operation(summary = "Activar, suspender o cerrar una campaña")
    Campana cambiarEstado(@PathVariable UUID campanaId, @Valid @RequestBody CambioDeEstado datos) {
        return campanas.cambiarEstado(campanaId, datos.estado());
    }

    private Ficha leer(DatosDeFicha datos) {
        return Ficha.de(datos.candidato(), leer(datos.territorio()), leer(datos.aval()), datos.color());
    }

    private Aval leer(NuevoAval datos) {
        if (datos == null) {
            return null;
        }
        return switch (datos.tipo()) {
            case PARTIDO -> Aval.dePartido(campanas.partido(datos.partido()));
            case COALICION -> Aval.deCoalicion(datos.agrupacion());
            case FIRMAS -> Aval.porFirmas(datos.agrupacion());
        };
    }

    private static Territorio leer(NuevoTerritorio datos) {
        return Territorio.de(datos.cargo(), datos.departamento(), datos.municipio(), datos.localidad());
    }
}
