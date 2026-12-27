package co.plataformaelectoral.dominio;

import java.time.LocalDate;
import java.time.ZoneId;

/**
 * De dónde salió un apoyo: en qué entrega llegó y en qué lugar del documento está.
 *
 * @param entregadoEl el día en que el líder lo entregó, que puede ser anterior al día en que se registra
 * @param archivo     {@code null} si no viene de un documento
 * @param hoja        {@code null} si el archivo no tiene hojas
 * @param renglon     {@code null} si no se conoce
 */
public record Procedencia(LocalDate entregadoEl, String archivo, Integer hoja, Integer renglon) {

    /** Los días se cuentan con la hora de Colombia: a las 8 de la noche de acá, en UTC ya es mañana. */
    public static final ZoneId COLOMBIA = ZoneId.of("America/Bogota");

    /** @param entregadoEl {@code null} si se entregó hoy */
    public static Procedencia de(LocalDate entregadoEl, String archivo, Integer hoja, Integer renglon, LocalDate hoy) {
        String limpio = Textos.opcional(archivo);
        if (entregadoEl != null && entregadoEl.isAfter(hoy)) {
            throw ReglaIncumplida.datoInvalido("La fecha de entrega no puede ser posterior a hoy.");
        }
        if (limpio == null && (hoja != null || renglon != null)) {
            throw ReglaIncumplida.datoInvalido("Para indicar la hoja o el renglón, di también de qué archivo.");
        }
        return new Procedencia(entregadoEl == null ? hoy : entregadoEl, limpio, hoja, renglon);
    }
}
