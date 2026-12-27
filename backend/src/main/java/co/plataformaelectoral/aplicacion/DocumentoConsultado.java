package co.plataformaelectoral.aplicacion;

import java.time.LocalDate;
import java.time.format.DateTimeFormatter;

import co.plataformaelectoral.dominio.Documento;

/**
 * Un documento junto con lo que resulta de compararlo con los demás.
 *
 * @param entregadoPor  el nombre del líder o sublíder que lo entregó
 * @param yaEntregadoEl en qué entrega vino antes este mismo archivo, o {@code null} si es la primera vez
 */
public record DocumentoConsultado(Documento documento, String entregadoPor, LocalDate yaEntregadoEl) {

    public enum Estado {
        /** Está guardado y falta sacar sus registros. */
        POR_LEER,
        /** El mismo líder ya había entregado este archivo: no se lee otra vez. */
        REPETIDO,
        RETIRADO
    }

    private static final DateTimeFormatter DIA = DateTimeFormatter.ofPattern("dd/MM/yyyy");

    public Estado estado() {
        if (documento.retiradoEn() != null) {
            return Estado.RETIRADO;
        }
        return yaEntregadoEl == null ? Estado.POR_LEER : Estado.REPETIDO;
    }

    public String explicacion() {
        return switch (estado()) {
            case POR_LEER -> "Guardado. Falta leer sus registros.";
            case REPETIDO -> "Es idéntico a uno que " + entregadoPor + " ya había entregado, con fecha "
                    + DIA.format(yaEntregadoEl) + ". No se lee otra vez, para no contar dos veces a las mismas personas.";
            case RETIRADO -> "Retirado: " + documento.motivoRetiro();
        };
    }
}
