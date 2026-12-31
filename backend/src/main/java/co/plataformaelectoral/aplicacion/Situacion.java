package co.plataformaelectoral.aplicacion;

/** Cómo queda un apoyo al compararlo con los listados de toda la campaña. La web le pone el color. */
public enum Situacion {
    /** Verde: no aparece en ningún otro listado y vota en el territorio de la campaña. Cuenta. */
    VALIDADO,
    /** Gris: no aparece en ningún otro listado, pero falta consultarla en la Registraduría. Cuenta. */
    SIN_VALIDAR,
    /** La Registraduría no la encontró: el número está equivocado o esa persona no puede votar. No cuenta. */
    FUERA_DEL_CENSO,
    /** Está en el censo, pero vota donde el candidato no aspira. No cuenta. */
    FUERA_DEL_TERRITORIO,
    /** Amarillo: otro líder también la entregó, pero este fue el primero. Cuenta. */
    REPETIDO_PRIMERO,
    /** Rojo: otro líder la entregó antes. No cuenta. */
    REPETIDO_DESPUES,
    /** El mismo líder ya la había entregado, por ejemplo en una hoja que vino dos veces. No suma otra vez. */
    DUPLICADO_PROPIO,
    /** Gris: falta que una persona lo mire, así que todavía no se compara. */
    POR_REVISAR,
    DESCARTADO,
    /** El número que está en la hoja no puede ser una cédula. No cuenta hasta que se corrija. */
    MAL_ESCRITA;

    public boolean cuenta() {
        return this == VALIDADO || this == SIN_VALIDAR || this == REPETIDO_PRIMERO;
    }
}
