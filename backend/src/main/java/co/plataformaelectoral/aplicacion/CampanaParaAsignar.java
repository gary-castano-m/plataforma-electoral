package co.plataformaelectoral.aplicacion;

import java.util.UUID;

/** Otra campaña de quien pregunta, y si un listado se le puede asignar. */
public record CampanaParaAsignar(UUID campanaId, String nombre, Estado estado, String explicacion) {

    public enum Estado {
        SE_PUEDE,
        /** Ya tiene el listado y, si se leyó, sus registros. */
        ASIGNADO,
        /** Tiene el documento, pero sus registros no pasaron solos: hay que asignarlo otra vez. */
        FALTAN_REGISTROS,
        NO_SE_PUEDE
    }
}
