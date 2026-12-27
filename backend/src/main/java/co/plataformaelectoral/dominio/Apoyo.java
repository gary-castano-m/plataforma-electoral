package co.plataformaelectoral.dominio;

import java.time.Instant;
import java.util.UUID;

/**
 * Una persona que un líder reporta como apoyo de la campaña.
 *
 * @param cedula      {@code null} si lo leído no tiene forma de cédula y falta corregirlo
 * @param nombre      {@code null} si no se alcanzó a leer y falta escribirlo
 * @param celular     opcional
 * @param puestoReportado dónde dice la persona que vota; opcional. El puesto oficial lo da la Registraduría
 * @param cedulaLeida lo que llegó, sin tocar: sirve para comparar después de una corrección
 * @param nombreLeido lo que llegó, sin tocar
 * @param procedencia de qué entrega, archivo y hoja salió
 * @param motivoDescarte por qué no servía; {@code null} si no se ha descartado
 * @param revisadoEn  cuándo lo confirmó o descartó una persona; {@code null} si nadie lo ha revisado
 */
public record Apoyo(
        UUID id,
        UUID campanaId,
        UUID liderId,
        Cedula cedula,
        String nombre,
        String celular,
        String puestoReportado,
        String cedulaLeida,
        String nombreLeido,
        Origen origen,
        Procedencia procedencia,
        EstadoApoyo estado,
        String motivoDescarte,
        Instant creadoEn,
        Instant revisadoEn) {

    /**
     * Decide si el apoyo entra confirmado o por revisar. Lo dudoso no se cuela, y tampoco se pierde.
     *
     * <p>Quien digita está frente a la pantalla y puede corregir, así que un dato malo se le devuelve.
     * Lo que viene de un documento no tiene a quién preguntarle en ese momento: se guarda por revisar.
     */
    public static Apoyo nuevo(Lider lider, DatosApoyo datos, Origen origen, Procedencia procedencia, Instant ahora) {
        Cedula cedula;
        String nombre;
        String celular;
        if (origen == Origen.DIGITACION) {
            cedula = Cedula.de(datos.cedula());
            nombre = Textos.nombreObligatorio(datos.nombre(), "de la persona");
            celular = Celular.digitado(datos.celular());
        } else {
            cedula = Cedula.siEsValida(datos.cedula()).orElse(null);
            nombre = Textos.limpiar(datos.nombre());
            celular = Celular.deDocumento(datos.celular());
            if (nombre.isEmpty() || nombre.length() > Textos.LARGO_MAXIMO) {
                nombre = null;
            }
        }
        boolean completo = cedula != null && nombre != null;
        EstadoApoyo estado = completo && origen.esLecturaExacta() ? EstadoApoyo.CONFIRMADO : EstadoApoyo.POR_REVISAR;
        return new Apoyo(
                UUID.randomUUID(), lider.campanaId(), lider.id(), cedula, nombre,
                celular, Textos.opcional(datos.puestoReportado()),
                Textos.original(datos.cedula()), Textos.original(datos.nombre()),
                origen, procedencia, estado, null, ahora, null);
    }

    /**
     * Una persona miró el documento y dice cuáles son los datos correctos. El celular y el puesto que no
     * mande ({@code null}) se quedan como se leyeron; si los manda vacíos, se borran.
     */
    public Apoyo confirmar(DatosApoyo correctos, Instant ahora) {
        exigirPorRevisar();
        return revisado(
                Cedula.de(correctos.cedula()), Textos.nombreObligatorio(correctos.nombre(), "de la persona"),
                correctos.celular() == null ? celular : Celular.digitado(correctos.celular()),
                correctos.puestoReportado() == null ? puestoReportado : Textos.opcional(correctos.puestoReportado()),
                EstadoApoyo.CONFIRMADO, null, ahora);
    }

    /** @param motivo obligatorio: de todo lo que no cuenta hay que poder decir por qué */
    public Apoyo descartar(String motivo, Instant ahora) {
        exigirPorRevisar();
        String porQue = Textos.opcional(motivo);
        if (porQue == null) {
            throw ReglaIncumplida.datoInvalido("Escribe por qué se descarta.");
        }
        return revisado(cedula, nombre, celular, puestoReportado, EstadoApoyo.DESCARTADO, porQue, ahora);
    }

    private void exigirPorRevisar() {
        if (estado != EstadoApoyo.POR_REVISAR) {
            throw ReglaIncumplida.conflicto("Este apoyo ya fue revisado: está " + estado.name().toLowerCase() + ".");
        }
    }

    private Apoyo revisado(
            Cedula cedula, String nombre, String celular, String puestoReportado, EstadoApoyo estado,
            String motivoDescarte, Instant ahora) {
        return new Apoyo(
                id, campanaId, liderId, cedula, nombre, celular, puestoReportado, cedulaLeida, nombreLeido,
                origen, procedencia, estado, motivoDescarte, creadoEn, ahora);
    }
}
