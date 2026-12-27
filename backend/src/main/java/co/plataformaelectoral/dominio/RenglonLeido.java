package co.plataformaelectoral.dominio;

/**
 * Un renglón de un documento, ya leído.
 *
 * @param sublider quién lo recogió, si la hoja lo dice; {@code null} si es del líder que entregó el documento
 * @param hoja     {@code null} si el archivo no tiene hojas
 * @param renglon  {@code null} si no se conoce
 * @param motivo   por qué hay que revisarlo, o dónde estaba antes si es repetido
 */
public record RenglonLeido(
        Resultado resultado, DatosApoyo datos, String sublider, Integer hoja, Integer renglon, String motivo) {

    /** Lo que concluyó quien leyó, después de comparar sus lecturas (decisiones 0007 y 0011). */
    public enum Resultado {
        /** Se leyó sin dudas y tiene forma de cédula. */
        LISTO,
        /** No se distingue bien: hay que mirar la hoja. */
        DUDOSO,
        /** Se leyó sin dudas, pero el número que está en la hoja no puede ser una cédula. */
        MAL_ESCRITO,
        /**
         * Ya venía en una hoja anterior del mismo líder. Si trae la cédula entra como cualquiera, y la repetición
         * se calcula al consultar. Si no la trae no hay con qué compararlo: se guarda descartado, para no revisarlo
         * dos veces.
         */
        REPETIDO
    }
}
