package co.plataformaelectoral.dominio;

import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.time.Instant;
import java.time.LocalDate;
import java.util.HexFormat;
import java.util.UUID;

/**
 * La ficha de un archivo que entregó un líder. El contenido se guarda aparte, en el almacén.
 *
 * @param listadoId    el mismo en todas las campañas a las que se asignó este listado. Si es de una sola, es su propio id
 * @param entregadoEl  el día en que el líder lo entregó, que puede ser anterior al día en que se sube
 * @param recibidoPor quién lo recibió de manos del líder; {@code null} si no se sabe
 * @param huella       SHA-256 del contenido: si dos archivos tienen la misma, son idénticos
 * @param leidoEn      cuándo se guardaron sus registros; {@code null} si falta leerlo
 * @param retiradoEn   {@code null} si sigue vigente
 * @param motivoRetiro por qué se retiró, por ejemplo "era de otro líder"
 */
public record Documento(
        UUID id,
        UUID campanaId,
        UUID listadoId,
        UUID liderId,
        LocalDate entregadoEl,
        String recibidoPor,
        String nombre,
        TipoDocumento tipo,
        long tamano,
        String huella,
        Instant creadoEn,
        Instant leidoEn,
        Instant retiradoEn,
        String motivoRetiro) {

    /** Un servicio de Cloud Run no recibe peticiones de más de 32 MiB: se deja un margen. */
    public static final int TAMANO_MAXIMO = 30 * 1024 * 1024;

    /** @param entregadoEl {@code null} si se entregó hoy */
    public static Documento nuevo(
            Lider lider, String nombre, byte[] contenido, LocalDate entregadoEl, String recibidoPor, Instant ahora) {
        LocalDate hoy = LocalDate.ofInstant(ahora, Procedencia.COLOMBIA);
        String limpio = Textos.nombreObligatorio(nombre, "del archivo");
        if (contenido.length == 0) {
            throw ReglaIncumplida.datoInvalido("El archivo está vacío.");
        }
        if (contenido.length > TAMANO_MAXIMO) {
            throw ReglaIncumplida.datoInvalido("El archivo pasa de 30 MB. Divídelo en partes y súbelas por separado.");
        }
        LocalDate fecha = Procedencia.de(entregadoEl, limpio, null, null, hoy).entregadoEl();
        UUID id = UUID.randomUUID();
        return new Documento(
                id, lider.campanaId(), id, lider.id(), fecha, Textos.opcional(recibidoPor), limpio,
                TipoDocumento.de(limpio, contenido), contenido.length, huella(contenido), ahora, null, null, null);
    }

    /** Solo se lee una vez: si no, sus registros quedarían dobles. */
    public Documento marcarLeido(Instant ahora) {
        if (retiradoEn != null) {
            throw ReglaIncumplida.conflicto("Este documento está retirado, así que no se lee.");
        }
        if (leidoEn != null) {
            throw ReglaIncumplida.conflicto("Este documento ya se leyó.");
        }
        return new Documento(
                id, campanaId, listadoId, liderId, entregadoEl, recibidoPor, nombre, tipo, tamano, huella, creadoEn, ahora, null, null);
    }

    /**
     * El mismo listado, en otra campaña y a nombre del mismo líder. No dice quién lo recibió: pudo ser un asistente del
     * otro candidato, y su nombre contaría de dónde viene.
     */
    public Documento para(Lider lider, Instant ahora) {
        if (retiradoEn != null) {
            throw ReglaIncumplida.conflicto("Este documento está retirado, así que no se asigna.");
        }
        return new Documento(UUID.randomUUID(), lider.campanaId(), listadoId, lider.id(), entregadoEl, null, nombre, tipo,
                tamano, huella, ahora, null, null, null);
    }

    /** Se subió por error. La ficha queda, con el motivo: nada desaparece sin explicación. */
    public Documento retirar(String motivo, Instant ahora) {
        if (retiradoEn != null) {
            throw ReglaIncumplida.conflicto("Este documento ya estaba retirado.");
        }
        String limpio = Textos.opcional(motivo);
        if (limpio == null) {
            throw ReglaIncumplida.datoInvalido("Escribe por qué se retira el documento.");
        }
        return new Documento(
                id, campanaId, listadoId, liderId, entregadoEl, recibidoPor, nombre, tipo, tamano, huella, creadoEn, leidoEn, ahora, limpio);
    }

    private static String huella(byte[] contenido) {
        try {
            return HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256").digest(contenido));
        } catch (NoSuchAlgorithmException e) {
            throw new IllegalStateException("Java siempre trae SHA-256", e);
        }
    }
}
