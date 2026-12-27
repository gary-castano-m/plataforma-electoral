package co.plataformaelectoral.aplicacion;

/** Por qué un registro entregado no cuenta. */
public enum MotivoResta {
    /** Está en una hoja que el mismo líder ya había entregado. */
    HOJA_REPETIDA,
    /** El mismo líder ya había entregado a esa persona, pero la hoja sí es nueva. */
    REGISTRO_REPETIDO,
    OTRO_LIDER_LO_ENTREGO_ANTES,
    POR_REVISAR,
    /** En la hoja está escrito un número que no puede ser una cédula. */
    CEDULA_MAL_ESCRITA,
    /** La Registraduría no encontró ese número. */
    FUERA_DEL_CENSO,
    /** Vota donde el candidato no aspira. */
    FUERA_DEL_TERRITORIO,
    DESCARTADO
}
