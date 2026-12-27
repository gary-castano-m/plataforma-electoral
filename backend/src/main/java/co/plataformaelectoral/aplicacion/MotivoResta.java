package co.plataformaelectoral.aplicacion;

/** Por qué un registro entregado no cuenta. */
public enum MotivoResta {
    /** Está en una hoja que el mismo líder ya había entregado. */
    HOJA_REPETIDA,
    /** El mismo líder ya había entregado a esa persona, pero la hoja sí es nueva. */
    REGISTRO_REPETIDO,
    OTRO_LIDER_LO_ENTREGO_ANTES,
    POR_REVISAR,
    DESCARTADO
}
