package co.plataformaelectoral.infraestructura.web;

import java.util.List;

import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import co.plataformaelectoral.aplicacion.GestionCampanas;
import co.plataformaelectoral.dominio.Partido;
import co.plataformaelectoral.dominio.Permiso;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;

@RestController
@RequestMapping("/api/partidos")
@Tag(name = "1. Campañas")
class PartidosController {

    private final GestionCampanas campanas;

    PartidosController(GestionCampanas campanas) {
        this.campanas = campanas;
    }

    @GetMapping
    @Exige(Permiso.VER)
    @Operation(summary = "Los partidos y movimientos que hoy pueden avalar candidatos, con su color")
    List<Partido> listar() {
        return campanas.partidos();
    }
}
