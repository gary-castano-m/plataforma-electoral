package co.plataformaelectoral.aplicacion;

import java.util.List;

/**
 * Lo que quedó guardado después de leer un documento.
 *
 * @param sublideresCreados los que venían en las hojas y todavía no existían
 */
public record LecturaRegistrada(
        DocumentoConsultado documento, long confirmados, long porRevisar, long malEscritos,
        List<String> sublideresCreados) {
}
