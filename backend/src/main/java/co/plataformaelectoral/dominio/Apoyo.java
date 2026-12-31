package co.plataformaelectoral.dominio;

import java.time.Instant;
import java.util.Objects;
import java.util.UUID;

/**
 * Una persona que un líder reporta como apoyo de la campaña.
 *
 * @param renglonId   el mismo en todas las campañas que recibieron este renglón. Si es de una sola, es su propio id
 * @param cedula      {@code null} si lo leído no tiene forma de cédula y falta corregirlo
 * @param nombre      {@code null} si no se alcanzó a leer y falta escribirlo
 * @param celular     opcional
 * @param puestoReportado dónde dice la persona que vota; opcional. El puesto oficial lo da la Registraduría
 * @param cedulaLeida lo que llegó, sin tocar: sirve para comparar después de una corrección
 * @param nombreLeido lo que llegó, sin tocar
 * @param procedencia de qué entrega, archivo y hoja salió
 * @param documentoId el documento subido del que se leyó; {@code null} si no salió de uno
 * @param motivoRevision por qué hay que revisarlo, si quien lo leyó lo explicó
 * @param cedulaMalEscrita el número imposible que está en la hoja; se conserva aunque después se corrija
 * @param motivoDescarte por qué no servía; {@code null} si no se ha descartado
 * @param revisadoEn  cuándo lo confirmó o descartó una persona; {@code null} si nadie lo ha revisado
 */
public record Apoyo(
        UUID id,
        UUID campanaId,
        UUID renglonId,
        UUID liderId,
        Cedula cedula,
        String nombre,
        String celular,
        String puestoReportado,
        String cedulaLeida,
        String nombreLeido,
        Origen origen,
        Procedencia procedencia,
        UUID documentoId,
        String motivoRevision,
        String cedulaMalEscrita,
        EstadoApoyo estado,
        String motivoDescarte,
        Instant creadoEn,
        Instant revisadoEn) {

    private static final String YA_VENIA = "el mismo renglón ya venía en una hoja anterior";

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
            nombre = nombreLegible(datos.nombre());
            celular = Celular.deDocumento(datos.celular());
        }
        boolean completo = cedula != null && nombre != null;
        EstadoApoyo estado = completo && origen.esLecturaExacta() ? EstadoApoyo.CONFIRMADO : EstadoApoyo.POR_REVISAR;
        UUID id = UUID.randomUUID();
        return new Apoyo(
                id, lider.campanaId(), id, lider.id(), cedula, nombre,
                celular, Textos.opcional(datos.puestoReportado()),
                Textos.original(datos.cedula()), Textos.original(datos.nombre()),
                origen, procedencia, null, null, null, estado, null, ahora, null);
    }

    /**
     * Lo que salió de leer un documento. Uno listo entra confirmado, aunque venga de una foto: ya pasó por dos
     * lecturas que coincidieron. Aun así se vuelve a mirar la forma, y lo que no la cumpla va a revisión.
     */
    public static Apoyo leido(Lider lider, Documento documento, RenglonLeido renglon, Instant ahora) {
        DatosApoyo datos = renglon.datos();
        Cedula cedula = Cedula.siEsValida(datos.cedula()).orElse(null);
        String nombre = nombreLegible(datos.nombre());
        String malEscrita = Textos.opcional(datos.cedula());
        EstadoApoyo estado = EstadoApoyo.POR_REVISAR;
        boolean repetido = renglon.resultado() == RenglonLeido.Resultado.REPETIDO;
        boolean completo = cedula != null && nombre != null;
        if (completo && (repetido || renglon.resultado() == RenglonLeido.Resultado.LISTO)) {
            estado = EstadoApoyo.CONFIRMADO;
        } else if (repetido) {
            estado = EstadoApoyo.DESCARTADO;
        } else if (renglon.resultado() == RenglonLeido.Resultado.MAL_ESCRITO && cedula == null && malEscrita != null) {
            estado = EstadoApoyo.MAL_ESCRITA;
        }
        UUID id = UUID.randomUUID();
        return new Apoyo(
                id, lider.campanaId(), id, lider.id(), cedula, nombre,
                Celular.deDocumento(datos.celular()), Textos.opcional(datos.puestoReportado()),
                Textos.original(datos.cedula()), Textos.original(datos.nombre()),
                documento.tipo().origen(),
                new Procedencia(documento.entregadoEl(), documento.nombre(), renglon.hoja(), renglon.renglon()),
                documento.id(),
                estado == EstadoApoyo.POR_REVISAR || estado == EstadoApoyo.DESCARTADO
                        ? Textos.opcional(renglon.motivo()) : null,
                estado == EstadoApoyo.MAL_ESCRITA ? malEscrita : null,
                estado, estado == EstadoApoyo.DESCARTADO ? YA_VENIA : null, ahora, null);
    }

    /**
     * Una persona miró el documento, o le preguntó al líder, y dice cuáles son los datos correctos. El celular y el puesto que no
     * mande ({@code null}) se quedan como se leyeron; si los manda vacíos, se borran.
     */
    public Apoyo confirmar(DatosApoyo correctos, Instant ahora) {
        exigirSinResolver();
        return conDatos(correctos, ahora);
    }

    /** Uno ya confirmado resultó mal leído, por ejemplo porque la Registraduría lo encontró en otra ciudad. */
    public Apoyo corregir(DatosApoyo correctos, Instant ahora) {
        if (estado != EstadoApoyo.CONFIRMADO) {
            throw ReglaIncumplida.conflicto("Solo se corrige lo que ya está confirmado.");
        }
        return conDatos(correctos, ahora);
    }

    private Apoyo conDatos(DatosApoyo correctos, Instant ahora) {
        return revisado(
                Cedula.de(correctos.cedula()), Textos.nombreObligatorio(correctos.nombre(), "de la persona"),
                correctos.celular() == null ? celular : Celular.digitado(correctos.celular()),
                correctos.puestoReportado() == null ? puestoReportado : Textos.opcional(correctos.puestoReportado()),
                cedulaMalEscrita, EstadoApoyo.CONFIRMADO, null, ahora);
    }

    /**
     * Una persona miró la hoja y el número imposible está escrito así. No es una duda nuestra: queda guardado como
     * está, no cuenta y se explica.
     *
     * @param comoEstaEscrita {@code null} si es igual a lo que se leyó
     */
    public Apoyo marcarMalEscrita(String comoEstaEscrita, Instant ahora) {
        if (estado != EstadoApoyo.POR_REVISAR) {
            throw yaRevisado();
        }
        String numero = Textos.opcional(comoEstaEscrita == null ? cedulaLeida : comoEstaEscrita);
        if (numero == null) {
            throw ReglaIncumplida.datoInvalido("Escribe el número tal como está en la hoja.");
        }
        if (Cedula.siEsValida(numero).isPresent()) {
            throw ReglaIncumplida.datoInvalido("Ese número sí tiene forma de cédula: confírmalo o descártalo.");
        }
        return revisado(null, nombre, celular, puestoReportado, numero, EstadoApoyo.MAL_ESCRITA, null, ahora);
    }

    /** "tiene 9 dígitos" */
    public String defectoDeLaCedula() {
        return Cedula.defecto(cedulaMalEscrita);
    }

    /** @param motivo obligatorio: de todo lo que no cuenta hay que poder decir por qué */
    public Apoyo descartar(String motivo, Instant ahora) {
        exigirSinResolver();
        String porQue = Textos.opcional(motivo);
        if (porQue == null) {
            throw ReglaIncumplida.datoInvalido("Escribe por qué se descarta.");
        }
        return revisado(cedula, nombre, celular, puestoReportado, cedulaMalEscrita, EstadoApoyo.DESCARTADO, porQue, ahora);
    }

    /**
     * El mismo renglón en otra campaña. Uno descartado allá se vuelve a mirar aquí: el motivo podía ser de ese candidato,
     * y contarlo revelaría que el listado también está en su campaña.
     */
    public Apoyo para(Lider lider, Documento documento, Instant ahora) {
        boolean descartado = estado == EstadoApoyo.DESCARTADO;
        return new Apoyo(
                UUID.randomUUID(), lider.campanaId(), renglonId, lider.id(), cedula, nombre, celular, puestoReportado,
                cedulaLeida, nombreLeido, origen, procedencia, documento.id(),
                descartado ? "falta decidir si este renglón sirve" : motivoRevision, cedulaMalEscrita,
                descartado ? EstadoApoyo.POR_REVISAR : estado, null, ahora, descartado ? null : revisadoEn);
    }

    /** Si nadie lo ha cambiado por su cuenta: dice lo mismo que el otro. */
    public boolean diceLoMismoQue(Apoyo otro) {
        return estado == otro.estado && Objects.equals(cedula, otro.cedula) && Objects.equals(nombre, otro.nombre);
    }

    private static String nombreLegible(String texto) {
        String nombre = Textos.limpiar(texto);
        return nombre.isEmpty() || nombre.length() > Textos.LARGO_MAXIMO ? null : nombre;
    }

    /** Uno mal escrito todavía se puede resolver: el líder puede averiguar el número correcto. */
    private void exigirSinResolver() {
        if (estado != EstadoApoyo.POR_REVISAR && estado != EstadoApoyo.MAL_ESCRITA) {
            throw yaRevisado();
        }
    }

    private ReglaIncumplida yaRevisado() {
        return ReglaIncumplida.conflicto(
                "Este apoyo ya fue revisado: está " + estado.name().toLowerCase().replace('_', ' ') + ".");
    }

    private Apoyo revisado(
            Cedula cedula, String nombre, String celular, String puestoReportado, String cedulaMalEscrita,
            EstadoApoyo estado, String motivoDescarte, Instant ahora) {
        return new Apoyo(
                id, campanaId, renglonId, liderId, cedula, nombre, celular, puestoReportado, cedulaLeida, nombreLeido,
                origen, procedencia, documentoId, motivoRevision, cedulaMalEscrita, estado, motivoDescarte, creadoEn, ahora);
    }
}
