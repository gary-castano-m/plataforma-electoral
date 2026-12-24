package co.plataformaelectoral.dominio;

import java.time.Instant;
import java.util.UUID;

/**
 * Una persona que un líder reporta como apoyo de la campaña.
 *
 * @param cedula      {@code null} si lo leído no tiene forma de cédula y falta corregirlo
 * @param nombre      {@code null} si no se alcanzó a leer y falta escribirlo
 * @param cedulaLeida lo que llegó, sin tocar: sirve para comparar después de una corrección
 * @param nombreLeido lo que llegó, sin tocar
 * @param revisadoEn  cuándo lo confirmó o descartó una persona; {@code null} si nadie lo ha revisado
 */
public record Apoyo(
        UUID id,
        UUID campanaId,
        UUID liderId,
        Cedula cedula,
        String nombre,
        String cedulaLeida,
        String nombreLeido,
        Origen origen,
        EstadoApoyo estado,
        Instant creadoEn,
        Instant revisadoEn) {

    /**
     * Decide si el apoyo entra confirmado o por revisar. Lo dudoso no se cuela, y tampoco se pierde.
     *
     * <p>Quien digita está frente a la pantalla y puede corregir, así que un dato malo se le devuelve.
     * Lo que viene de un documento no tiene a quién preguntarle en ese momento: se guarda por revisar.
     */
    public static Apoyo nuevo(Lider lider, String cedulaLeida, String nombreLeido, Origen origen, Instant ahora) {
        Cedula cedula;
        String nombre;
        if (origen == Origen.DIGITACION) {
            cedula = Cedula.de(cedulaLeida);
            nombre = Textos.nombreObligatorio(nombreLeido, "de la persona");
        } else {
            cedula = Cedula.siEsValida(cedulaLeida).orElse(null);
            nombre = Textos.limpiar(nombreLeido);
            if (nombre.isEmpty() || nombre.length() > Textos.LARGO_MAXIMO) {
                nombre = null;
            }
        }
        boolean completo = cedula != null && nombre != null;
        EstadoApoyo estado = completo && origen.esLecturaExacta() ? EstadoApoyo.CONFIRMADO : EstadoApoyo.POR_REVISAR;
        return new Apoyo(
                UUID.randomUUID(), lider.campanaId(), lider.id(), cedula, nombre,
                Textos.original(cedulaLeida), Textos.original(nombreLeido),
                origen, estado, ahora, null);
    }

    /** Una persona miró el documento y dice cuáles son los datos correctos. */
    public Apoyo confirmar(String cedulaCorrecta, String nombreCorrecto, Instant ahora) {
        exigirPorRevisar();
        return revisado(
                Cedula.de(cedulaCorrecta), Textos.nombreObligatorio(nombreCorrecto, "de la persona"),
                EstadoApoyo.CONFIRMADO, ahora);
    }

    public Apoyo descartar(Instant ahora) {
        exigirPorRevisar();
        return revisado(cedula, nombre, EstadoApoyo.DESCARTADO, ahora);
    }

    private void exigirPorRevisar() {
        if (estado != EstadoApoyo.POR_REVISAR) {
            throw ReglaIncumplida.conflicto("Este apoyo ya fue revisado: está " + estado.name().toLowerCase() + ".");
        }
    }

    private Apoyo revisado(Cedula cedula, String nombre, EstadoApoyo estado, Instant ahora) {
        return new Apoyo(
                id, campanaId, liderId, cedula, nombre, cedulaLeida, nombreLeido, origen, estado, creadoEn, ahora);
    }
}
