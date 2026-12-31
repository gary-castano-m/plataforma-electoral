package co.plataformaelectoral.infraestructura.web;

import java.time.Instant;
import java.time.LocalDate;
import java.util.List;
import java.util.UUID;

import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestAttribute;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

import co.plataformaelectoral.aplicacion.ApoyoConsultado;
import co.plataformaelectoral.aplicacion.Explicacion;
import co.plataformaelectoral.aplicacion.FiltroApoyos;
import co.plataformaelectoral.aplicacion.GestionApoyos;
import co.plataformaelectoral.aplicacion.ResumenLider;
import co.plataformaelectoral.aplicacion.Situacion;
import co.plataformaelectoral.aplicacion.Totales;
import co.plataformaelectoral.aplicacion.Zona;
import co.plataformaelectoral.dominio.Apoyo;
import co.plataformaelectoral.dominio.ConsultaCenso;
import co.plataformaelectoral.dominio.DatosApoyo;
import co.plataformaelectoral.dominio.EstadoApoyo;
import co.plataformaelectoral.dominio.Origen;
import co.plataformaelectoral.dominio.Permiso;
import co.plataformaelectoral.dominio.Procedencia;
import co.plataformaelectoral.dominio.Usuario;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.media.Schema;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

@RestController
@RequestMapping("/api/campanas/{campanaId}")
@Tag(name = "3. Apoyos")
class ApoyosController {

    record NuevoApoyo(
            @NotNull UUID liderId,
            @Size(max = 200) @Schema(example = "1.900.000.101") String cedula,
            @Size(max = 500) @Schema(example = "Ana Prueba Uno") String nombre,
            @Size(max = 200) @Schema(nullable = true, example = "3000000001", description = "Opcional") String celular,
            @Size(max = 200) @Schema(nullable = true, example = "Colegio de Prueba",
                    description = "Opcional. Donde dice la persona que vota; el oficial lo da la Registraduría")
            String puestoReportado,
            @NotNull Origen origen,
            @Schema(nullable = true, example = "2026-12-21",
                    description = "Cuándo lo entregó el líder. Si falta, hoy") LocalDate entregadoEl,
            @Size(max = 300) @Schema(nullable = true, example = "lunes.pdf",
                    description = "Opcional. El documento de donde salió") String archivo,
            @Min(1) @Schema(nullable = true, example = "2") Integer hoja,
            @Min(1) @Schema(nullable = true, example = "5") Integer renglon) {

        DatosApoyo datos() {
            return new DatosApoyo(cedula, nombre, celular, puestoReportado);
        }
    }

    record DatosCorrectos(
            @Schema(example = "1.900.000.101") String cedula,
            @Schema(example = "Ana Prueba Uno") String nombre,
            @Size(max = 200) @Schema(nullable = true, example = "3000000001", description = "Opcional") String celular,
            @Size(max = 200) @Schema(nullable = true, example = "Colegio de Prueba",
                    description = "Opcional. Donde dice la persona que vota; el oficial lo da la Registraduría")
            String puestoReportado) {

        DatosApoyo datos() {
            return new DatosApoyo(cedula, nombre, celular, puestoReportado);
        }
    }

    record Descarte(@Size(max = 300) @Schema(example = "El renglón está tachado") String motivo) {
    }

    record MalEscrita(
            @Size(max = 200) @Schema(nullable = true, example = "190000010",
                    description = "El número tal como está en la hoja. Si falta, el que se leyó") String cedula) {
    }

    record Censo(
            ConsultaCenso.Resultado resultado, String departamento, String municipio, String puesto, String direccion,
            String mesa, String novedad, String consultadoPor, Instant consultadoEn,
            @Schema(description = "Si el puesto que dice la hoja es el oficial") ConsultaCenso.Contraste puestoDeLaHoja,
            @Schema(description = "En una campaña de edil: falta decir en qué localidad queda el puesto")
            boolean faltaLocalidad,
            @Schema(description = "La que dice la lista de puestos, para que una persona la confirme")
            String localidadSugerida,
            @Schema(description = "Se consultó antes del censo definitivo: hay que repetirla") boolean provisional) {

        static Censo de(ApoyoConsultado consultado) {
            ConsultaCenso c = consultado.censo();
            return c == null ? null : new Censo(
                    c.resultado(), c.departamento(), c.municipio(), c.puesto(), c.direccion(), c.mesa(), c.novedad(),
                    c.consultadoPor(), c.consultadoEn(), consultado.contraste(), consultado.faltaLocalidad(),
                    consultado.localidadSugerida(), consultado.esProvisional());
        }
    }

    record ApoyoRespuesta(
            UUID id, UUID liderId, String entregadoPor, String cedula, String nombre, String celular,
            String puestoReportado, String cedulaLeida, String nombreLeido,
            Origen origen, Procedencia procedencia,
            @Schema(description = "El documento subido del que salió, si salió de uno") UUID documentoId,
            EstadoApoyo estado,
            @Schema(description = "Qué duda dejó la lectura, si la explicó") String motivoRevision,
            @Schema(description = "El número imposible que está en la hoja") String cedulaMalEscrita,
            String motivoDescarte,
            Instant creadoEn, Instant revisadoEn,
            @Schema(description = "VALIDADO es verde, SIN_VALIDAR y POR_REVISAR son gris, REPETIDO_PRIMERO amarillo y REPETIDO_DESPUES rojo. "
                    + "DUPLICADO_PROPIO: el mismo líder ya la había entregado")
            Situacion situacion,
            @Schema(description = "Qué pasó con este registro, en palabras")
            String advertencia,
            @Schema(description = "Solo en DUPLICADO_PROPIO: dónde estaba la primera vez") Procedencia yaEstabaEn,
            List<String> otrosLideres,
            @Schema(description = "Lo que respondió la Registraduría. Falta mientras no se haya consultado") Censo censo) {

        static ApoyoRespuesta de(ApoyoConsultado consultado) {
            Apoyo apoyo = consultado.apoyo();
            return new ApoyoRespuesta(
                    apoyo.id(), apoyo.liderId(), consultado.entregadoPor(),
                    apoyo.cedula() == null ? null : apoyo.cedula().numero(),
                    apoyo.nombre(), apoyo.celular(), apoyo.puestoReportado(), apoyo.cedulaLeida(), apoyo.nombreLeido(),
                    apoyo.origen(), apoyo.procedencia(), apoyo.documentoId(), apoyo.estado(),
                    apoyo.motivoRevision(), apoyo.cedulaMalEscrita(), apoyo.motivoDescarte(),
                    apoyo.creadoEn(), apoyo.revisadoEn(),
                    consultado.situacion(), consultado.explicacion(), consultado.yaEstabaEn(),
                    consultado.otrosLideres(), Censo.de(consultado));
        }
    }

    record Parte(long cantidad, @Schema(description = "De lo entregado, de 0 a 100") double porcentaje) {
    }

    record TotalesRespuesta(
            long entregados, Parte cuentan, Parte validados, Parte sinValidar, Parte repetidosPrimero, Parte repetidosDespues,
            Parte duplicados, Parte porRevisar, Parte descartados, Parte malEscritos, Parte fueraDelCenso, Parte fueraDelTerritorio,
            @Schema(description = "De los que cuentan, los que todavía no se sabe si votan en el territorio de la campaña") Parte porComprobar,
            String descripcion) {

        static TotalesRespuesta de(Totales t) {
            return new TotalesRespuesta(
                    t.entregados(), parte(t, t.cuentan()), parte(t, t.validados()), parte(t, t.sinValidar()), parte(t, t.repetidosPrimero()),
                    parte(t, t.repetidosDespues()), parte(t, t.duplicados()), parte(t, t.porRevisar()), parte(t, t.descartados()),
                    parte(t, t.malEscritos()), parte(t, t.fueraDelCenso()),
                    parte(t, t.fueraDelTerritorio()), parte(t, t.porComprobar()),
                    t.descripcion());
        }

        private static Parte parte(Totales t, long cantidad) {
            return new Parte(cantidad, t.porcentaje(cantidad));
        }
    }

    record ResumenRespuesta(
            UUID liderId, String nombre, UUID liderPadreId, TotalesRespuesta propio, TotalesRespuesta conSublideres) {

        static ResumenRespuesta de(ResumenLider r) {
            return new ResumenRespuesta(r.liderId(), r.nombre(), r.liderPadreId(),
                    TotalesRespuesta.de(r.propio()), TotalesRespuesta.de(r.conSublideres()));
        }
    }

    private final GestionApoyos apoyos;

    ApoyosController(GestionApoyos apoyos) {
        this.apoyos = apoyos;
    }

    @PostMapping("/apoyos")
    @ResponseStatus(HttpStatus.CREATED)
    @Exige(value = Permiso.PROCESAR, anota = "Registró un apoyo")
    @Operation(summary = "Registrar un apoyo")
    ApoyoRespuesta registrar(@PathVariable UUID campanaId, @Valid @RequestBody NuevoApoyo datos) {
        Procedencia procedencia = Procedencia.de(
                datos.entregadoEl(), datos.archivo(), datos.hoja(), datos.renglon(), apoyos.hoy());
        return ApoyoRespuesta.de(
                apoyos.registrar(campanaId, datos.liderId(), datos.datos(), datos.origen(), procedencia));
    }

    @GetMapping("/apoyos")
    @Exige(Permiso.VER)
    @Operation(summary = "Ver los apoyos de toda la campaña, de un líder (solo o con su gente) o de un grupo, en orden de llegada")
    List<ApoyoRespuesta> listar(
            @PathVariable UUID campanaId,
            @RequestParam(required = false) UUID liderId,
            @Parameter(description = "true: también los de todos los que ese líder tiene por debajo")
            @RequestParam(defaultValue = "false") boolean conSublideres,
            @RequestParam(required = false) UUID grupoId,
            @RequestParam(required = false) EstadoApoyo estado,
            @RequestParam(required = false) Situacion situacion,
            @Parameter(description = "Solo los que votan ahí, según la Registraduría. Los demás datos de la zona lo acotan")
            @RequestParam(required = false) String departamento,
            @RequestParam(required = false) String municipio,
            @RequestParam(required = false) String localidad,
            @Parameter(description = "true: los puestos de los que no se sabe la localidad")
            @RequestParam(defaultValue = "false") boolean sinLocalidad,
            @RequestParam(required = false) String puesto,
            @RequestParam(defaultValue = "0") @Min(0) int pagina,
            @RequestParam(defaultValue = "50") @Min(1) @Max(200) int tamano) {
        Zona zona = departamento == null ? null : new Zona(departamento, municipio, localidad, sinLocalidad, puesto);
        return apoyos.listar(campanaId, new FiltroApoyos(
                        liderId, conSublideres, grupoId, estado, situacion, zona, pagina, tamano)).stream()
                .map(ApoyoRespuesta::de)
                .toList();
    }

    @PostMapping("/apoyos/{apoyoId}/confirmacion")
    @Exige(value = Permiso.PROCESAR, anota = "Confirmó un registro")
    @Operation(summary = "Confirmar un apoyo por revisar o mal escrito, con los datos correctos")
    ApoyoRespuesta confirmar(
            @PathVariable UUID campanaId, @PathVariable UUID apoyoId, @Valid @RequestBody DatosCorrectos datos,
            @RequestAttribute(Porteria.QUIEN) Usuario quien) {
        return ApoyoRespuesta.de(apoyos.confirmar(campanaId, apoyoId, datos.datos(), quien));
    }

    @PostMapping("/apoyos/{apoyoId}/correccion")
    @Exige(value = Permiso.PROCESAR, anota = "Corrigió un registro")
    @Operation(summary = "Corregir uno ya confirmado que se leyó mal. Con otra cédula, hay que consultarla de nuevo")
    ApoyoRespuesta corregir(
            @PathVariable UUID campanaId, @PathVariable UUID apoyoId, @Valid @RequestBody DatosCorrectos datos,
            @RequestAttribute(Porteria.QUIEN) Usuario quien) {
        return ApoyoRespuesta.de(apoyos.corregir(campanaId, apoyoId, datos.datos(), quien));
    }

    @PostMapping("/apoyos/{apoyoId}/descarte")
    @Exige(value = Permiso.PROCESAR, anota = "Descartó un registro")
    @Operation(summary = "Descartar un apoyo por revisar o mal escrito, diciendo por qué")
    ApoyoRespuesta descartar(
            @PathVariable UUID campanaId, @PathVariable UUID apoyoId, @Valid @RequestBody Descarte datos) {
        return ApoyoRespuesta.de(apoyos.descartar(campanaId, apoyoId, datos.motivo()));
    }

    @PostMapping("/apoyos/{apoyoId}/mal-escrita")
    @Exige(value = Permiso.PROCESAR, anota = "Marcó una cédula como mal escrita")
    @Operation(summary = "Decir que el número imposible está escrito así en la hoja. No cuenta, y se puede corregir después")
    ApoyoRespuesta marcarMalEscrita(
            @PathVariable UUID campanaId, @PathVariable UUID apoyoId, @Valid @RequestBody MalEscrita datos,
            @RequestAttribute(Porteria.QUIEN) Usuario quien) {
        return ApoyoRespuesta.de(apoyos.marcarMalEscrita(campanaId, apoyoId, datos.cedula(), quien));
    }

    @GetMapping("/resumen")
    @Exige(Permiso.VER)
    @Operation(summary = "Ver los totales de cada líder y sublíder, con porcentajes")
    List<ResumenRespuesta> resumir(@PathVariable UUID campanaId) {
        return apoyos.resumirPorLider(campanaId).stream().map(ResumenRespuesta::de).toList();
    }

    @GetMapping("/explicacion")
    @Exige(Permiso.VER)
    @Operation(summary = "Ver por qué no cuenta todo lo que entregó la campaña, un líder (solo o con su gente) o un grupo")
    Explicacion explicar(
            @PathVariable UUID campanaId,
            @RequestParam(required = false) UUID liderId,
            @Parameter(description = "true: también los de todos los que ese líder tiene por debajo")
            @RequestParam(defaultValue = "false") boolean conSublideres,
            @RequestParam(required = false) UUID grupoId) {
        return apoyos.explicar(campanaId, liderId, conSublideres, grupoId);
    }
}
