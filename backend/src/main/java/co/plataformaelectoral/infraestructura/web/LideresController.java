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

import co.plataformaelectoral.aplicacion.GestionLideres;
import co.plataformaelectoral.dominio.Lider;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.media.Schema;
import io.swagger.v3.oas.annotations.tags.Tag;

@RestController
@RequestMapping("/api/campanas/{campanaId}/lideres")
@Tag(name = "2. Líderes")
class LideresController {

    record NuevoLider(
            @Schema(example = "Marta Prueba") String nombre,
            @Schema(nullable = true, example = "null",
                    description = "Solo para un sublíder: el id del líder al que pertenece") UUID liderPadreId) {
    }

    record CedulaDelLider(
            @Schema(nullable = true, example = "1900000201", description = "Vacía para borrarla") String cedula) {
    }

    record LiderRespuesta(UUID id, String nombre, String cedula, UUID liderPadreId, UUID grupoId, boolean esSublider) {

        static LiderRespuesta de(Lider lider) {
            return new LiderRespuesta(lider.id(), lider.nombre(),
                    lider.cedula() == null ? null : lider.cedula().numero(), lider.liderPadreId(), lider.grupoId(), lider.esSublider());
        }
    }

    private final GestionLideres lideres;

    LideresController(GestionLideres lideres) {
        this.lideres = lideres;
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    @Operation(summary = "Crear un líder o un sublíder")
    LiderRespuesta crear(@PathVariable UUID campanaId, @RequestBody NuevoLider datos) {
        return LiderRespuesta.de(lideres.crear(campanaId, datos.nombre(), datos.liderPadreId()));
    }

    @PutMapping("/{liderId}/cedula")
    @Operation(summary = "Anotar la cédula de un líder o sublíder. Opcional: distingue a dos que se llaman igual")
    LiderRespuesta anotarCedula(
            @PathVariable UUID campanaId, @PathVariable UUID liderId, @RequestBody CedulaDelLider datos) {
        return LiderRespuesta.de(lideres.anotarCedula(campanaId, liderId, datos.cedula()));
    }

    @GetMapping
    @Operation(summary = "Ver los líderes de la campaña")
    List<LiderRespuesta> listar(@PathVariable UUID campanaId) {
        return lideres.listar(campanaId).stream().map(LiderRespuesta::de).toList();
    }
}
