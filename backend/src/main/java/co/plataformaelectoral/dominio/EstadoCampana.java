package co.plataformaelectoral.dominio;

public enum EstadoCampana {
    ACTIVA,
    /** En pausa: se consulta, pero no recibe datos. Puede volver a estar activa. */
    SUSPENDIDA,
    /** Terminada: se consulta y no se vuelve a abrir. */
    CERRADA
}
