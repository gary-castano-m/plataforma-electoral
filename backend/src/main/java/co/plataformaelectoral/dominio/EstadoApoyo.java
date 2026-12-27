package co.plataformaelectoral.dominio;

public enum EstadoApoyo {
    /** Una persona tiene que mirarlo antes de que cuente. */
    POR_REVISAR,
    /** Los datos están bien capturados. Todavía no significa que la Registraduría lo haya validado. */
    CONFIRMADO,
    /** No servía. Se conserva para saber qué pasó con ese renglón, pero no cuenta. */
    DESCARTADO,
    /** En la hoja está escrito un número que no puede ser una cédula. No cuenta, y se puede corregir después. */
    MAL_ESCRITA
}
