package co.plataformaelectoral.aplicacion;

import java.time.LocalDate;

import co.plataformaelectoral.dominio.Lider;

/**
 * Alguien del directorio que coincide con lo que se buscó.
 *
 * @param trabajaPara   el líder del que depende, o {@code null}
 * @param entregas      cuántos documentos suyos hay, sin los retirados
 * @param ultimaEntrega {@code null} si no ha entregado
 * @param otraCedula    coincide en otra cosa, pero tiene una cédula distinta de la que se buscó
 */
public record LiderEncontrado(
        Lider lider, String campana, String trabajaPara, Parecido motivo, long entregas, LocalDate ultimaEntrega,
        boolean otraCedula) {

    public String explicacion() {
        String coincide = switch (motivo) {
            case CODIGO -> "Es su código.";
            case CEDULA -> "Coincide la cédula.";
            case CELULAR -> "Coincide el celular.";
            case NOMBRE -> "Coincide el nombre.";
            case NOMBRE_PARECIDO -> "El nombre o el apodo se parece.";
        };
        String entrego = entregas == 0 ? " No ha entregado documentos."
                : " Ha entregado " + entregas + (entregas == 1 ? " documento" : " documentos")
                        + "; el último, el " + Lugar.dia(ultimaEntrega) + ".";
        return coincide + (otraCedula ? " Ojo: tiene otra cédula, puede ser otra persona." : "") + entrego;
    }
}
