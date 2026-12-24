package co.plataformaelectoral.aplicacion;

/** Cómo queda un apoyo al compararlo con los listados de toda la campaña. La web le pone el color. */
public enum Situacion {
    /** Verde: no aparece en ningún otro listado. */
    UNICO,
    /** Amarillo: otro líder también la entregó, pero este fue el primero. Cuenta. */
    REPETIDO_PRIMERO,
    /** Rojo: otro líder la entregó antes. No cuenta. */
    REPETIDO_DESPUES,
    /** Falta que una persona lo mire, así que todavía no se compara. */
    POR_REVISAR,
    DESCARTADO
}
