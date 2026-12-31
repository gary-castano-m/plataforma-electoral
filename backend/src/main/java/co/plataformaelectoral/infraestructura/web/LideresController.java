package co.plataformaelectoral.infraestructura.web;

import java.time.LocalDate;
import java.util.List;
import java.util.UUID;

import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

import co.plataformaelectoral.aplicacion.GestionLideres;
import co.plataformaelectoral.aplicacion.LiderEncontrado;
import co.plataformaelectoral.aplicacion.Parecido;
import co.plataformaelectoral.dominio.Lider;
import co.plataformaelectoral.dominio.Permiso;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.media.Schema;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Size;

@RestController
@RequestMapping("/api/campanas/{campanaId}/lideres")
@Tag(name = "2. Líderes")
class LideresController {

    record NuevoLider(
            @Schema(example = "Marta Prueba") String nombre,
            @Schema(nullable = true, example = "null",
                    description = "Solo para un sublíder: el id del líder al que pertenece") UUID liderPadreId,
            @Schema(nullable = true, example = "null", description = "Opcional") String cedula,
            @Schema(nullable = true, example = "null", description = "Opcional") String celular,
            @Size(max = 200) @Schema(nullable = true, example = "null", description = "Opcional") String apodo,
            @Schema(nullable = true, description = "true: ya se miró el directorio y no es ninguno de los que se parecen")
            Boolean esOtraPersona) {
    }

    record CedulaDelLider(
            @Schema(nullable = true, example = "1900000201", description = "Vacía para borrarla") String cedula) {
    }

    record ContactoDelLider(
            @Schema(nullable = true, example = "3000000001", description = "Vacío para borrarlo") String celular,
            @Size(max = 200) @Schema(nullable = true, example = "La Mona", description = "Vacío para borrarlo") String apodo) {
    }

    record LiderRespuesta(
            UUID id, @Schema(example = "L-0042", description = "El mismo en todas las campañas") String codigo,
            String nombre, String cedula, String celular, String apodo, UUID liderPadreId, UUID grupoId, boolean esSublider) {

        static LiderRespuesta de(Lider lider) {
            return new LiderRespuesta(lider.id(), lider.codigo().toString(), lider.nombre(),
                    lider.cedula() == null ? null : lider.cedula().numero(), lider.celular(), lider.apodo(),
                    lider.liderPadreId(), lider.grupoId(), lider.esSublider());
        }
    }

    record EncontradoRespuesta(
            LiderRespuesta lider, String trabajaPara, Parecido motivo, long entregas, LocalDate ultimaEntrega,
            String explicacion) {

        static EncontradoRespuesta de(LiderEncontrado e) {
            return new EncontradoRespuesta(LiderRespuesta.de(e.lider()), e.trabajaPara(), e.motivo(), e.entregas(),
                    e.ultimaEntrega(), e.explicacion());
        }
    }

    private final GestionLideres lideres;

    LideresController(GestionLideres lideres) {
        this.lideres = lideres;
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    @Exige(value = Permiso.RECIBIR, anota = "Inscribió a un líder o sublíder")
    @Operation(summary = "Crear un líder o un sublíder. Si alguien de la campaña se parece, responde 409 y dice quién")
    LiderRespuesta crear(@PathVariable UUID campanaId, @Valid @RequestBody NuevoLider datos) {
        return LiderRespuesta.de(lideres.inscribir(campanaId, datos.nombre(), datos.liderPadreId(), datos.cedula(),
                datos.celular(), datos.apodo(), Boolean.TRUE.equals(datos.esOtraPersona())));
    }

    @GetMapping("/directorio")
    @Exige(Permiso.RECIBIR)
    @Operation(summary = "Buscar a un líder o sublíder de la campaña por cédula, celular o nombre, antes de crearlo")
    List<EncontradoRespuesta> buscar(
            @PathVariable UUID campanaId, @RequestParam(required = false) String cedula,
            @RequestParam(required = false) String celular, @RequestParam(required = false) String nombre) {
        return lideres.buscarEnElDirectorio(campanaId, cedula, celular, nombre).stream()
                .map(EncontradoRespuesta::de).toList();
    }

    @PutMapping("/{liderId}/cedula")
    @Exige(value = Permiso.PROCESAR, anota = "Cambió la cédula de un líder")
    @Operation(summary = "Anotar la cédula de un líder o sublíder. Opcional: distingue a dos que se llaman igual")
    LiderRespuesta anotarCedula(
            @PathVariable UUID campanaId, @PathVariable UUID liderId, @RequestBody CedulaDelLider datos) {
        return LiderRespuesta.de(lideres.anotarCedula(campanaId, liderId, datos.cedula()));
    }

    @PutMapping("/{liderId}/contacto")
    @Exige(value = Permiso.PROCESAR, anota = "Cambió el celular o el apodo de un líder")
    @Operation(summary = "Anotar el celular y el apodo de un líder o sublíder. Son opcionales y ayudan a reconocerlo")
    LiderRespuesta anotarContacto(
            @PathVariable UUID campanaId, @PathVariable UUID liderId, @Valid @RequestBody ContactoDelLider datos) {
        return LiderRespuesta.de(lideres.anotarContacto(campanaId, liderId, datos.celular(), datos.apodo()));
    }

    @GetMapping
    @Exige(Permiso.VER)
    @Operation(summary = "Ver los líderes de la campaña")
    List<LiderRespuesta> listar(@PathVariable UUID campanaId) {
        return lideres.listar(campanaId).stream().map(LiderRespuesta::de).toList();
    }
}
