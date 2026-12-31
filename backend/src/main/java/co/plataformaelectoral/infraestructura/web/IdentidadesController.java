package co.plataformaelectoral.infraestructura.web;

import java.util.List;
import java.util.UUID;

import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

import co.plataformaelectoral.aplicacion.GestionIdentidades;
import co.plataformaelectoral.aplicacion.GestionLideres;
import co.plataformaelectoral.aplicacion.LiderEnCampana;
import co.plataformaelectoral.aplicacion.Parecido;
import co.plataformaelectoral.aplicacion.PosibleMismoLider;
import co.plataformaelectoral.dominio.CodigoLider;
import co.plataformaelectoral.dominio.Permiso;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotNull;

/** Igual que las alertas, es solo para quien administra: compara a los líderes de todas las campañas. */
@RestController
@RequestMapping("/api/identidades")
@Tag(name = "8. Quién es quién (interno)")
class IdentidadesController {

    record Pareja(@NotNull UUID unLiderId, @NotNull UUID otroLiderId) {
    }

    record Separacion(@NotNull UUID liderId) {
    }

    record Lugar(UUID campanaId, String campana, LideresController.LiderRespuesta lider) {

        static Lugar de(LiderEnCampana l) {
            return new Lugar(l.lider().campanaId(), l.campana(), LideresController.LiderRespuesta.de(l.lider()));
        }
    }

    record Pregunta(Parecido motivo, Lugar uno, Lugar otro, String pregunta) {

        static Pregunta de(PosibleMismoLider p) {
            return new Pregunta(p.motivo(), Lugar.de(p.uno()), Lugar.de(p.otro()), p.pregunta());
        }
    }

    record EnElDirectorio(UUID campanaId, String campana, LideresController.EncontradoRespuesta encontrado) {
    }

    private final GestionIdentidades identidades;
    private final GestionLideres lideres;

    IdentidadesController(GestionIdentidades identidades, GestionLideres lideres) {
        this.lideres = lideres;
        this.identidades = identidades;
    }

    @GetMapping("/por-aclarar")
    @Exige(Permiso.ADMINISTRAR)
    @Operation(summary = "Ver los líderes de campañas distintas que podrían ser la misma persona")
    List<Pregunta> porAclarar(@RequestParam(required = false) UUID liderId) {
        return identidades.porAclarar(liderId).stream().map(Pregunta::de).toList();
    }

    @GetMapping("/directorio")
    @Exige(Permiso.ADMINISTRAR)
    @Operation(summary = "Buscar a un líder o sublíder en todas las campañas, por cédula, celular o nombre")
    List<EnElDirectorio> buscar(
            @RequestParam(required = false) String cedula, @RequestParam(required = false) String celular,
            @RequestParam(required = false) String nombre) {
        return lideres.buscarEnElDirectorio(null, cedula, celular, nombre).stream()
                .map(e -> new EnElDirectorio(
                        e.lider().campanaId(), e.campana(), LideresController.EncontradoRespuesta.de(e)))
                .toList();
    }

    @GetMapping("/{codigo}")
    @Exige(Permiso.ADMINISTRAR)
    @Operation(summary = "Ver en qué campañas está una persona, por su código: L-0042")
    List<Lugar> dondeEsta(@PathVariable String codigo) {
        return identidades.dondeEsta(CodigoLider.de(codigo)).stream().map(Lugar::de).toList();
    }

    @PostMapping("/union")
    @Exige(value = Permiso.ADMINISTRAR, anota = "Unió a dos líderes como la misma persona")
    @Operation(summary = "Decir que dos líderes son la misma persona. Quedan con el código más antiguo")
    List<Lugar> unir(@Valid @RequestBody Pareja datos) {
        return identidades.unir(datos.unLiderId(), datos.otroLiderId()).stream().map(Lugar::de).toList();
    }

    @PostMapping("/distincion")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    @Exige(value = Permiso.ADMINISTRAR, anota = "Dijo que dos líderes son personas distintas")
    @Operation(summary = "Decir que dos líderes que se parecen son personas distintas. No se vuelve a preguntar")
    void distinguir(@Valid @RequestBody Pareja datos) {
        identidades.distinguir(datos.unLiderId(), datos.otroLiderId());
    }

    @PostMapping("/separacion")
    @Exige(value = Permiso.ADMINISTRAR, anota = "Separó a un líder que estaba unido a otro")
    @Operation(summary = "Deshacer una unión equivocada: el líder recupera su código")
    LideresController.LiderRespuesta separar(@Valid @RequestBody Separacion datos) {
        return LideresController.LiderRespuesta.de(identidades.separar(datos.liderId()));
    }
}
