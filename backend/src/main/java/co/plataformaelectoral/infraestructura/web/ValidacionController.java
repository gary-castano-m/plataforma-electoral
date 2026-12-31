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
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

import co.plataformaelectoral.aplicacion.GestionValidacion;
import co.plataformaelectoral.aplicacion.PersonaPorConsultar;
import co.plataformaelectoral.dominio.ConsultaCenso;
import co.plataformaelectoral.dominio.Permiso;
import co.plataformaelectoral.dominio.Usuario;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.media.Schema;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

@RestController
@RequestMapping("/api/campanas/{campanaId}/validacion")
@Tag(name = "6. Validación")
class ValidacionController {

    record RespuestaDelCenso(
            @Size(max = 200) @Schema(example = "1900000101") String cedula,
            @NotNull ConsultaCenso.Resultado resultado,
            @Size(max = 200) @Schema(nullable = true, example = "BOLIVAR") String departamento,
            @Size(max = 200) @Schema(nullable = true, example = "CARTAGENA") String municipio,
            @Size(max = 200) @Schema(nullable = true, example = "COLEGIO DE PRUEBA") String puesto,
            @Size(max = 200) @Schema(nullable = true, example = "CALLE INVENTADA 1") String direccion,
            @Size(max = 200) @Schema(nullable = true, example = "4") String mesa,
            @Size(max = 500) @Schema(nullable = true, description = "Lo que dijo la página si no la encontró")
            String novedad) {

        /** Quien resolvió el captcha y vio la respuesta es quien entró: no se escribe a mano. */
        GestionValidacion.Respuesta respuesta(Usuario quien) {
            return new GestionValidacion.Respuesta(
                    cedula, resultado, departamento, municipio, puesto, direccion, mesa, novedad, quien.nombre());
        }
    }

    record LocalidadDelPuesto(
            @NotBlank @Size(max = 200) @Schema(example = "CARTAGENA") String municipio,
            @NotBlank @Size(max = 200) @Schema(example = "COLEGIO DE PRUEBA") String puesto,
            @NotBlank @Size(max = 200) @Schema(example = "De la Virgen y Turística") String localidad) {
    }

    private final GestionValidacion validacion;

    ValidacionController(GestionValidacion validacion) {
        this.validacion = validacion;
    }

    @GetMapping("/pendientes")
    @Exige(value = Permiso.PROCESAR, anota = "Pidió las cédulas que faltan por validar")
    @Operation(summary = "Ver las cédulas que falta consultar en la Registraduría, cada una una sola vez")
    List<PersonaPorConsultar> pendientes(
            @PathVariable UUID campanaId, @RequestParam(defaultValue = "50") @Min(1) @Max(200) int cuantas) {
        return validacion.pendientes(campanaId, cuantas);
    }

    @PostMapping
    @Exige(value = Permiso.PROCESAR, anota = "Anotó una respuesta de la Registraduría")
    @Operation(summary = "Anotar lo que respondió la Registraduría. Devuelve cómo quedaron los registros de esa persona")
    List<ApoyosController.ApoyoRespuesta> registrar(
            @PathVariable UUID campanaId, @Valid @RequestBody RespuestaDelCenso datos,
            @RequestAttribute(Porteria.QUIEN) Usuario quien) {
        return validacion.registrar(campanaId, datos.respuesta(quien)).stream()
                .map(ApoyosController.ApoyoRespuesta::de)
                .toList();
    }

    @PutMapping("/puestos")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    @Exige(value = Permiso.PROCESAR, anota = "Dijo en qué localidad queda un puesto")
    @Operation(summary = "En una campaña de edil: decir en qué localidad queda un puesto, tal como lo escribe la Registraduría")
    void ubicarPuesto(@PathVariable UUID campanaId, @Valid @RequestBody LocalidadDelPuesto datos) {
        validacion.ubicarPuesto(campanaId, datos.municipio(), datos.puesto(), datos.localidad());
    }
}
