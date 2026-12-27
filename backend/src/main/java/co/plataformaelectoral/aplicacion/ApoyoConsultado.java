package co.plataformaelectoral.aplicacion;

import java.time.Instant;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.util.List;

import co.plataformaelectoral.dominio.Apoyo;

/**
 * Un apoyo junto con lo que resulta de compararlo con los demás. La situación no se guarda, se calcula al
 * consultar: el registro de un líder pasa de único a repetido cuando otro entrega después a la misma persona.
 *
 * @param entregadoPor el nombre del líder o sublíder que lo entregó
 * @param yaEntregadoEn cuándo la había entregado antes este mismo líder, o {@code null} si es la primera vez
 * @param otrosLideres quiénes más entregaron a esta persona, en orden de llegada
 */
public record ApoyoConsultado(Apoyo apoyo, String entregadoPor, Situacion situacion, Instant yaEntregadoEn, List<String> otrosLideres) {

    private static final DateTimeFormatter DIA =
            DateTimeFormatter.ofPattern("dd/MM/yyyy").withZone(ZoneId.of("America/Bogota"));

    /** Lo que se le explica a quien mira el listado; {@code null} si no hay nada que advertir. */
    public String advertencia() {
        return switch (situacion) {
            case REPETIDO_PRIMERO -> "Repetida: después también la entregó " + nombres() + ". Cuenta aquí.";
            case REPETIDO_DESPUES -> "Repetida: también está en el listado de " + nombres()
                    + ". No cuenta aquí, porque otro líder la entregó primero.";
            case DUPLICADO_PROPIO -> "Duplicado: " + entregadoPor + " ya la había entregado el "
                    + DIA.format(yaEntregadoEn) + ". No suma otra vez.";
            case POR_REVISAR -> "Falta que una persona la revise.";
            case SIN_VALIDAR -> "No se repite. Falta consultarla en la Registraduría.";
            case DESCARTADO -> null;
        };
    }

    private String nombres() {
        return String.join(", ", otrosLideres);
    }
}
