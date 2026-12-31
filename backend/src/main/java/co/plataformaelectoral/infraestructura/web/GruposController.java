package co.plataformaelectoral.infraestructura.web;

import java.util.List;
import java.util.UUID;

import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

import co.plataformaelectoral.aplicacion.GestionApoyos;
import co.plataformaelectoral.aplicacion.GestionGrupos;
import co.plataformaelectoral.aplicacion.ResumenGrupo;
import co.plataformaelectoral.dominio.Grupo;
import co.plataformaelectoral.dominio.Permiso;
import co.plataformaelectoral.infraestructura.web.ApoyosController.TotalesRespuesta;
import co.plataformaelectoral.infraestructura.web.LideresController.LiderRespuesta;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.media.Schema;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotNull;

@RestController
@RequestMapping("/api/campanas/{campanaId}")
@Tag(name = "4. Grupos")
class GruposController {

    record NuevoGrupo(@Schema(example = "Nueva Generación") String nombre) {
    }

    record GrupoRespuesta(UUID id, String nombre) {

        static GrupoRespuesta de(Grupo grupo) {
            return new GrupoRespuesta(grupo.id(), grupo.nombre());
        }
    }

    record GrupoDelLider(@NotNull UUID grupoId) {
    }

    record ResumenGrupoRespuesta(
            UUID grupoId, String nombre, long lideres, long sublideres, TotalesRespuesta totales) {

        static ResumenGrupoRespuesta de(ResumenGrupo r) {
            return new ResumenGrupoRespuesta(
                    r.grupoId(), r.nombre(), r.lideres(), r.sublideres(), TotalesRespuesta.de(r.totales()));
        }
    }

    private final GestionGrupos grupos;
    private final GestionApoyos apoyos;

    GruposController(GestionGrupos grupos, GestionApoyos apoyos) {
        this.grupos = grupos;
        this.apoyos = apoyos;
    }

    @PostMapping("/grupos")
    @ResponseStatus(HttpStatus.CREATED)
    @Exige(value = Permiso.PROCESAR, anota = "Creó un grupo")
    @Operation(summary = "Crear un grupo")
    GrupoRespuesta crear(@PathVariable UUID campanaId, @RequestBody NuevoGrupo datos) {
        return GrupoRespuesta.de(grupos.crear(campanaId, datos.nombre()));
    }

    @GetMapping("/grupos")
    @Exige(Permiso.VER)
    @Operation(summary = "Ver los grupos de la campaña")
    List<GrupoRespuesta> listar(@PathVariable UUID campanaId) {
        return grupos.listar(campanaId).stream().map(GrupoRespuesta::de).toList();
    }

    @GetMapping("/grupos/resumen")
    @Exige(Permiso.VER)
    @Operation(summary = "Ver los totales de cada grupo, con porcentajes")
    List<ResumenGrupoRespuesta> resumir(@PathVariable UUID campanaId) {
        return apoyos.resumirPorGrupo(campanaId).stream().map(ResumenGrupoRespuesta::de).toList();
    }

    @PutMapping("/lideres/{liderId}/grupo")
    @Exige(value = Permiso.PROCESAR, anota = "Metió a un líder en un grupo")
    @Operation(summary = "Meter a un líder en un grupo; sus sublíderes entran con él. Si estaba en otro, se cambia")
    LiderRespuesta meter(
            @PathVariable UUID campanaId, @PathVariable UUID liderId, @Valid @RequestBody GrupoDelLider datos) {
        return LiderRespuesta.de(grupos.ubicarLider(campanaId, liderId, datos.grupoId()));
    }

    @DeleteMapping("/lideres/{liderId}/grupo")
    @Exige(value = Permiso.PROCESAR, anota = "Sacó a un líder de su grupo")
    @Operation(summary = "Sacar a un líder de su grupo")
    LiderRespuesta sacar(@PathVariable UUID campanaId, @PathVariable UUID liderId) {
        return LiderRespuesta.de(grupos.ubicarLider(campanaId, liderId, null));
    }
}
