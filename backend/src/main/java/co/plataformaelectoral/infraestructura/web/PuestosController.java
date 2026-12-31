package co.plataformaelectoral.infraestructura.web;

import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import co.plataformaelectoral.aplicacion.ConsultaPuestos;
import co.plataformaelectoral.dominio.Permiso;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.tags.Tag;

@RestController
@RequestMapping("/api/puestos")
@Tag(name = "9. Puestos de votación")
class PuestosController {

    private final ConsultaPuestos puestos;

    PuestosController(ConsultaPuestos puestos) {
        this.puestos = puestos;
    }

    @GetMapping
    @Exige(Permiso.VER)
    @Operation(summary = "Ver los puestos de votación de la lista vigente, de un municipio o de todos")
    ConsultaPuestos.Lista buscar(
            @Parameter(example = "Mompox") @RequestParam(required = false) String municipio,
            @Parameter(description = "Una parte del nombre del puesto") @RequestParam(required = false) String nombre) {
        return puestos.buscar(municipio, nombre);
    }
}
