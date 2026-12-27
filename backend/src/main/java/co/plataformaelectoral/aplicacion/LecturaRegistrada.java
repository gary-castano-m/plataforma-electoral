package co.plataformaelectoral.aplicacion;

import java.util.List;

/**
 * Lo que quedó guardado después de leer un documento.
 *
 * @param descartados       los repetidos que no traían la cédula
 * @param sublideresCreados los que venían en las hojas y todavía no existían
 */
public record LecturaRegistrada(
        DocumentoConsultado documento, long confirmados, long porRevisar, long malEscritos, long descartados,
        List<String> sublideresCreados) {
}
