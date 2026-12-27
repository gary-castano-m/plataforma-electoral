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
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

import co.plataformaelectoral.aplicacion.DocumentoConsultado;
import co.plataformaelectoral.aplicacion.GestionDocumentos;
import co.plataformaelectoral.dominio.Documento;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.media.Schema;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;

@RestController
@RequestMapping("/api/campanas/{campanaId}")
@Tag(name = "5. Documentos")
class DocumentosController {

    record DocumentoRespuesta(
            UUID id, UUID liderId, String entregadoPor, LocalDate entregadoEl, String nombre, long tamano,
            Instant subidoEn, DocumentoConsultado.Estado estado, String explicacion) {

        static DocumentoRespuesta de(DocumentoConsultado consultado) {
            Documento d = consultado.documento();
            return new DocumentoRespuesta(
                    d.id(), d.liderId(), consultado.entregadoPor(), d.entregadoEl(), d.nombre(), d.tamano(),
                    d.creadoEn(), consultado.estado(), consultado.explicacion());
        }
    }

    record Retiro(@Schema(example = "Era de otro líder") String motivo) {
    }

    private final GestionDocumentos documentos;

    DocumentosController(GestionDocumentos documentos) {
        this.documentos = documentos;
    }

    /**
     * El archivo viaja solo, como bytes, y no en un formulario. Un formulario lo puede enviar cualquier página
     * que tengas abierta en el navegador; con este tipo de contenido, el navegador primero pide permiso.
     */
    @PostMapping(path = "/lideres/{liderId}/documentos", consumes = MediaType.APPLICATION_OCTET_STREAM_VALUE)
    @ResponseStatus(HttpStatus.CREATED)
    @Operation(summary = "Subir un documento de un líder: PDF, foto, Word, Excel o CSV, de máximo 30 MB")
    DocumentoRespuesta recibir(
            @PathVariable UUID campanaId,
            @PathVariable UUID liderId,
            @Parameter(example = "hoja-1.pdf") @RequestParam String nombre,
            @Parameter(description = "El día en que lo entregó el líder. Si falta, hoy")
            @RequestParam(required = false) LocalDate entregadoEl,
            InputStream cuerpo) throws IOException {
        // Se lee un byte más del máximo: alcanza para saber que se pasó, sin cargar en memoria un archivo enorme.
        byte[] contenido = cuerpo.readNBytes(Documento.TAMANO_MAXIMO + 1);
        return DocumentoRespuesta.de(documentos.recibir(campanaId, liderId, nombre, contenido, entregadoEl));
    }

    @GetMapping("/documentos")
    @Operation(summary = "Ver los documentos de la campaña o de un líder, los más recientes primero")
    List<DocumentoRespuesta> listar(
            @PathVariable UUID campanaId,
            @RequestParam(required = false) UUID liderId,
            @RequestParam(defaultValue = "0") @Min(0) int pagina,
            @RequestParam(defaultValue = "50") @Min(1) @Max(200) int tamano) {
        return documentos.listar(campanaId, liderId, pagina, tamano).stream().map(DocumentoRespuesta::de).toList();
    }

    @GetMapping("/documentos/{documentoId}/archivo")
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

    @PostMapping("/documentos/{documentoId}/retiro")
    @Operation(summary = "Retirar un documento que se subió por error, diciendo por qué")
    DocumentoRespuesta retirar(
            @PathVariable UUID campanaId, @PathVariable UUID documentoId, @RequestBody Retiro datos) {
        return DocumentoRespuesta.de(documentos.retirar(campanaId, documentoId, datos.motivo()));
    }
}
