package co.plataformaelectoral.infraestructura.web;

import java.time.Instant;
import java.util.List;
import java.util.Set;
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

import co.plataformaelectoral.aplicacion.Actividad;
import co.plataformaelectoral.aplicacion.ClaveEntregada;
import co.plataformaelectoral.aplicacion.GestionUsuarios;
import co.plataformaelectoral.dominio.Permiso;
import co.plataformaelectoral.dominio.Rol;
import co.plataformaelectoral.dominio.Usuario;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.media.Schema;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

/** Solo para el administrador. */
@RestController
@RequestMapping("/api/usuarios")
@Tag(name = "8. Usuarios")
class UsuariosController {

    record DatosDeUsuario(
            @Size(max = 200) @Schema(example = "marta.perez") String usuario,
            @Size(max = 500) @Schema(example = "Marta Pérez") String nombre,
            @NotNull Rol rol,
            @Schema(nullable = true, description = "Una sola para el candidato y su asistente. Para el tuyo, las que quieras")
            Set<@NotNull UUID> campanas) {

        Set<UUID> deCampanas() {
            return campanas == null ? Set.of() : campanas;
        }
    }

    record Activacion(@NotNull Boolean activo) {
    }

    record UsuarioRespuesta(
            UUID id, String usuario, String nombre, Rol rol, Set<UUID> campanas, boolean activo,
            @Schema(description = "Todavía tiene la contraseña temporal") boolean debeCambiarClave,
            Instant ultimaEntradaEn) {

        static UsuarioRespuesta de(Usuario u) {
            return new UsuarioRespuesta(u.id(), u.usuario(), u.nombre(), u.rol(), u.campanas(), u.activo(),
                    u.debeCambiarClave(), u.ultimaEntradaEn());
        }
    }

    record ClaveRespuesta(
            UsuarioRespuesta usuario,
            @Schema(description = "Para dársela a la persona. No se puede volver a ver") String claveTemporal) {

        static ClaveRespuesta de(ClaveEntregada entregada) {
            return new ClaveRespuesta(UsuarioRespuesta.de(entregada.usuario()), entregada.clave());
        }
    }

    private final GestionUsuarios usuarios;

    UsuariosController(GestionUsuarios usuarios) {
        this.usuarios = usuarios;
    }

    @GetMapping
    @Exige(Permiso.ADMINISTRAR)
    @Operation(summary = "Ver los usuarios")
    List<UsuarioRespuesta> listar() {
        return usuarios.listar().stream().map(UsuarioRespuesta::de).toList();
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    @Exige(value = Permiso.ADMINISTRAR, anota = "Creó un usuario")
    @Operation(summary = "Crear un usuario. Devuelve su contraseña temporal, que solo se ve esta vez")
    ClaveRespuesta crear(@Valid @RequestBody DatosDeUsuario datos) {
        return ClaveRespuesta.de(usuarios.crear(datos.usuario(), datos.nombre(), datos.rol(), datos.deCampanas()));
    }

    @PutMapping("/{usuarioId}")
    @Exige(value = Permiso.ADMINISTRAR, anota = "Cambió los datos o las campañas de un usuario")
    @Operation(summary = "Cambiar el usuario, el nombre, el rol o las campañas. Vale de inmediato")
    UsuarioRespuesta cambiar(@PathVariable UUID usuarioId, @Valid @RequestBody DatosDeUsuario datos) {
        return UsuarioRespuesta.de(
                usuarios.cambiar(usuarioId, datos.usuario(), datos.nombre(), datos.rol(), datos.deCampanas()));
    }

    @PutMapping("/{usuarioId}/activo")
    @Exige(value = Permiso.ADMINISTRAR, anota = "Activó o desactivó un usuario")
    @Operation(summary = "Desactivar a alguien lo saca de una vez. No se borra, para saber qué hizo")
    UsuarioRespuesta activar(@PathVariable UUID usuarioId, @Valid @RequestBody Activacion datos) {
        return UsuarioRespuesta.de(usuarios.activar(usuarioId, datos.activo()));
    }

    @PostMapping("/{usuarioId}/clave-temporal")
    @Exige(value = Permiso.ADMINISTRAR, anota = "Dio una contraseña temporal")
    @Operation(summary = "Dar otra contraseña temporal a quien olvidó la suya")
    ClaveRespuesta darClaveTemporal(@PathVariable UUID usuarioId) {
        return ClaveRespuesta.de(usuarios.darClaveTemporal(usuarioId));
    }

    @GetMapping("/{usuarioId}/actividad")
    @Exige(Permiso.ADMINISTRAR)
    @Operation(summary = "Ver qué ha hecho un usuario, lo más reciente primero")
    List<Actividad> actividad(
            @PathVariable UUID usuarioId, @RequestParam(defaultValue = "0") @Min(0) int pagina,
            @RequestParam(defaultValue = "50") @Min(1) @Max(200) int tamano) {
        return usuarios.actividad(usuarioId, pagina, tamano);
    }
}
