package co.plataformaelectoral.aplicacion;

import java.util.List;

import co.plataformaelectoral.dominio.Apoyo;
import co.plataformaelectoral.dominio.Procedencia;

/**
 * Un apoyo junto con lo que resulta de compararlo con los demás. La situación no se guarda, se calcula al
 * consultar: el registro de un líder pasa de único a repetido cuando otro entrega después a la misma persona.
 *
 * @param entregadoPor el nombre del líder o sublíder que lo entregó
 * @param yaEstabaEn   dónde la había entregado antes este mismo líder, o {@code null} si es la primera vez
 * @param otrosLideres quiénes más entregaron a esta persona, en orden de llegada
 */
public record ApoyoConsultado(
        Apoyo apoyo, String entregadoPor, Situacion situacion, Procedencia yaEstabaEn, List<String> otrosLideres) {

    /** Qué pasó con este registro, en palabras. Siempre hay una explicación. */
    public String explicacion() {
        return switch (situacion) {
            case SIN_VALIDAR -> "No se repite. Falta consultarla en la Registraduría.";
            case REPETIDO_PRIMERO -> "Repetida: después también la entregó " + nombres() + ". Cuenta aquí.";
            case REPETIDO_DESPUES -> "Repetida: también está en el listado de " + nombres()
                    + ". No cuenta aquí, porque otro líder la entregó primero.";
            case DUPLICADO_PROPIO -> "Duplicado: " + entregadoPor + " ya la había entregado el "
                    + Lugar.conFecha(yaEstabaEn) + ". No suma otra vez.";
            case POR_REVISAR -> "Todavía no cuenta: " + loQueFalta();
            case MAL_ESCRITA -> "No cuenta: la cédula está mal escrita en la hoja. " + apoyo.cedulaMalEscrita() + " "
                    + apoyo.defectoDeLaCedula() + ". Se puede corregir si el líder da el número correcto.";
            case DESCARTADO -> "No cuenta: se descartó"
                    + (apoyo.motivoDescarte() == null ? "." : " por este motivo: " + apoyo.motivoDescarte());
        };
    }

    private String loQueFalta() {
        if (apoyo.motivoRevision() != null) {
            return "una persona debe mirar la hoja. Motivo: " + apoyo.motivoRevision() + ".";
        }
        if (apoyo.cedula() == null) {
            return "lo que se leyó no tiene forma de cédula y una persona debe corregirlo.";
        }
        if (apoyo.nombre() == null) {
            return "no se alcanzó a leer el nombre y una persona debe escribirlo.";
        }
        return "la leyó una máquina y una persona debe confirmarla.";
    }

    private String nombres() {
        return String.join(", ", otrosLideres);
    }
}
