package co.plataformaelectoral.dominio;

/** Lo que se puede hacer. Cada operación de la plataforma pide uno, y cada rol tiene los suyos. */
public enum Permiso {
    /** Mirar los resultados de la campaña. No cambia nada. */
    VER,
    /** Recibir listados: subir documentos, y buscar e inscribir a quien los entrega. */
    RECIBIR,
    /** Trabajar los registros: revisar, corregir, descartar, validar, y organizar líderes y grupos. */
    PROCESAR,
    /** Lo que mira o cambia varias campañas a la vez: crearlas, las alertas entre rivales y los usuarios. */
    ADMINISTRAR
}
