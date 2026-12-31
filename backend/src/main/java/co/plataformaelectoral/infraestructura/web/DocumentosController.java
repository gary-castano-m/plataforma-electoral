package co.plataformaelectoral.infraestructura.web;

import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.time.Instant;
import java.time.LocalDate;
import java.util.List;
import java.util.UUID;

import org.springframework.http.ContentDisposition;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestAttribute;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

import co.plataformaelectoral.aplicacion.CampanaParaAsignar;
import co.plataformaelectoral.aplicacion.DocumentoConsultado;
import co.plataformaelectoral.aplicacion.GestionDocumentos;
import co.plataformaelectoral.aplicacion.GestionLecturas;
import co.plataformaelectoral.aplicacion.GestionReparto;
import co.plataformaelectoral.aplicacion.LecturaRegistrada;
import co.plataformaelectoral.dominio.DatosApoyo;
import co.plataformaelectoral.dominio.Documento;
import co.plataformaelectoral.dominio.Permiso;
import co.plataformaelectoral.dominio.RenglonLeido;
import co.plataformaelectoral.dominio.Rol;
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
@Tag(name = "5. Documentos")
class DocumentosController {

    record DocumentoRespuesta(
            UUID id, UUID liderId, String entregadoPor, LocalDate entregadoEl, String recibidoPor, String nombre,
            long tamano, Instant subidoEn, DocumentoConsultado.Estado estado, String explicacion) {

        static DocumentoRespuesta de(DocumentoConsultado consultado) {
            Documento d = consultado.documento();
            return new DocumentoRespuesta(
                    d.id(), d.liderId(), consultado.entregadoPor(), d.entregadoEl(), d.recibidoPor(), d.nombre(),
                    d.tamano(), d.creadoEn(), consultado.estado(), consultado.explicacion());
        }
    }

    record Renglon(
            @NotNull @Schema(description = "LISTO cuenta de una vez, DUDOSO va a revisión, MAL_ESCRITO no cuenta y "
                    + "REPETIDO ya venía en una hoja anterior del mismo líder")
            RenglonLeido.Resultado resultado,
            @Size(max = 200) @Schema(example = "1900000101") String cedula,
            @Size(max = 500) @Schema(example = "Ana Prueba Uno") String nombre,
            @Size(max = 200) @Schema(nullable = true) String celular,
            @Size(max = 200) @Schema(nullable = true) String puestoReportado,
            @Size(max = 200) @Schema(nullable = true, description = "Quién lo recogió, si la hoja lo dice") String sublider,
            @Min(1) @Schema(nullable = true, example = "1") Integer hoja,
            @Min(1) @Schema(nullable = true, example = "5") Integer renglon,
            @Size(max = 500) @Schema(nullable = true, description = "Por qué es dudoso, o dónde estaba antes si es repetido") String motivo) {

        RenglonLeido leido() {
            return new RenglonLeido(
                    resultado, new DatosApoyo(cedula, nombre, celular, puestoReportado), sublider, hoja, renglon, motivo);
        }
    }

    record Lectura(@NotNull @Size(max = 10_000) List<@NotNull @Valid Renglon> renglones) {
    }

    record LecturaRespuesta(
            DocumentoRespuesta documento, long confirmados, long porRevisar, long malEscritos, long descartados,
            List<String> sublideresCreados) {
    }

    record Asignacion(
            @Schema(description = "La autorización de estas personas también cubre a ese candidato") Boolean autorizado,
            @Schema(description = "true: los líderes que se parecen a uno de la otra campaña son otras personas")
            Boolean esOtraPersona) {
    }

    record Retiro(@Schema(example = "Era de otro líder") String motivo) {
    }

    private final GestionDocumentos documentos;
    private final GestionLecturas lecturas;
    private final GestionReparto reparto;

    DocumentosController(GestionDocumentos documentos, GestionLecturas lecturas, GestionReparto reparto) {
        this.documentos = documentos;
        this.lecturas = lecturas;
        this.reparto = reparto;
    }

    /** El archivo viaja solo, como bytes, y no en un formulario. */
    @PostMapping(path = "/lideres/{liderId}/documentos", consumes = MediaType.APPLICATION_OCTET_STREAM_VALUE)
    @ResponseStatus(HttpStatus.CREATED)
    @Exige(value = Permiso.RECIBIR, anota = "Subió un documento")
    @Operation(summary = "Subir un documento de un líder: PDF, foto, Word, Excel o CSV, de máximo 30 MB")
    DocumentoRespuesta recibir(
            @PathVariable UUID campanaId,
            @PathVariable UUID liderId,
            @Parameter(example = "hoja-1.pdf") @RequestParam String nombre,
            @Parameter(description = "El día en que lo entregó el líder. Si falta, hoy")
            @RequestParam(required = false) LocalDate entregadoEl,
            @Parameter(description = "Quién recibió el listado de manos del líder. Si lo sube el asistente de un candidato, "
                    + "siempre es él")
            @RequestParam(required = false) @Size(max = 200) String recibidoPor,
            @RequestAttribute(Porteria.QUIEN) Usuario quien,
            InputStream cuerpo) throws IOException {
        // Se lee un byte más del máximo: alcanza para saber que se pasó, sin cargar en memoria un archivo enorme.
        byte[] contenido = cuerpo.readNBytes(Documento.TAMANO_MAXIMO + 1);
        // A Gary y a sus asistentes les puede llegar un listado que recibió otro; a los del candidato, no.
        String receptor = quien.rol() == Rol.ASISTENTE_DE_CLIENTE ? quien.nombre() : recibidoPor;
        return DocumentoRespuesta.de(documentos.recibir(campanaId, liderId, nombre, contenido, entregadoEl, receptor));
    }

    @GetMapping("/documentos")
    @Exige(Permiso.RECIBIR)
    @Operation(summary = "Ver los documentos de la campaña o de un líder, los más recientes primero")
    List<DocumentoRespuesta> listar(
            @PathVariable UUID campanaId,
            @RequestParam(required = false) UUID liderId,
            @RequestParam(defaultValue = "0") @Min(0) int pagina,
            @RequestParam(defaultValue = "50") @Min(1) @Max(200) int tamano) {
        return documentos.listar(campanaId, liderId, pagina, tamano).stream().map(DocumentoRespuesta::de).toList();
    }

    @GetMapping("/documentos/{documentoId}/archivo")
    @Exige(value = Permiso.RECIBIR, anota = "Abrió un documento")
    @Operation(summary = "Abrir el archivo")
    ResponseEntity<byte[]> abrir(@PathVariable UUID campanaId, @PathVariable UUID documentoId) {
        GestionDocumentos.Archivo archivo = documentos.abrir(campanaId, documentoId);
        Documento documento = archivo.documento();
        ContentDisposition.Builder forma =
                documento.tipo().seVeEnElNavegador() ? ContentDisposition.inline() : ContentDisposition.attachment();
        return ResponseEntity.ok()
                .contentType(MediaType.parseMediaType(documento.tipo().mime()))
                .header(HttpHeaders.CONTENT_DISPOSITION,
                        forma.filename(documento.nombre(), StandardCharsets.UTF_8).build().toString())
                // El navegador no debe adivinar otro tipo ni dejar copias: son datos personales.
                .header("X-Content-Type-Options", "nosniff")
                .header(HttpHeaders.CACHE_CONTROL, "no-store")
                .body(archivo.contenido());
    }

    @PostMapping("/documentos/{documentoId}/lectura")
    @ResponseStatus(HttpStatus.CREATED)
    @Exige(value = Permiso.PROCESAR, anota = "Guardó los registros leídos de un documento")
    @Operation(summary = "Guardar los registros que se leyeron de un documento. Se guardan todos o ninguno")
    LecturaRespuesta registrarLectura(
            @PathVariable UUID campanaId,
            @PathVariable UUID documentoId,
            @Parameter(description = "true: crea los sublíderes que vienen en las hojas y todavía no existen")
            @RequestParam(defaultValue = "false") boolean crearSublideres,
            @Valid @RequestBody Lectura datos) {
        LecturaRegistrada r = lecturas.registrar(
                campanaId, documentoId, datos.renglones().stream().map(Renglon::leido).toList(), crearSublideres);
        return new LecturaRespuesta(
                DocumentoRespuesta.de(r.documento()), r.confirmados(), r.porRevisar(), r.malEscritos(),
                r.descartados(), r.sublideresCreados());
    }

    @GetMapping("/documentos/{documentoId}/campanas")
    @Exige(Permiso.PROCESAR)
    @Operation(summary = "Ver a cuáles de tus otras campañas se puede asignar este listado")
    List<CampanaParaAsignar> opciones(
            @PathVariable UUID campanaId, @PathVariable UUID documentoId, @RequestAttribute(Porteria.QUIEN) Usuario quien) {
        return reparto.opciones(campanaId, documentoId, quien);
    }

    @PostMapping("/documentos/{documentoId}/campanas/{destinoId}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    @Exige(value = Permiso.PROCESAR, anota = "Asignó un listado a otra campaña")
    @Operation(summary = "Asignar el listado a otra campaña que no compite con esta. Si un líder se parece a uno de allá, responde 409")
    void asignar(
            @PathVariable UUID campanaId, @PathVariable UUID documentoId, @PathVariable UUID destinoId,
            @RequestBody Asignacion datos, @RequestAttribute(Porteria.QUIEN) Usuario quien) {
        reparto.asignar(campanaId, documentoId, destinoId, Boolean.TRUE.equals(datos.autorizado()),
                Boolean.TRUE.equals(datos.esOtraPersona()), quien);
    }

    @PostMapping("/documentos/{documentoId}/retiro")
    @Exige(value = Permiso.PROCESAR, anota = "Retiró un documento")
    @Operation(summary = "Retirar un documento que se subió por error, diciendo por qué. Sus registros dejan de contar")
    DocumentoRespuesta retirar(
            @PathVariable UUID campanaId, @PathVariable UUID documentoId, @RequestBody Retiro datos) {
        return DocumentoRespuesta.de(documentos.retirar(campanaId, documentoId, datos.motivo()));
    }
}
