package co.plataformaelectoral.dominio;

import java.time.Instant;
import java.time.LocalDate;

/**
 * Desde cuándo la Registraduría muestra el censo con el que se va a votar. Antes, la persona todavía puede cambiar de
 * puesto, o ya lo cambió y la consulta no lo refleja: lo que se consulte sirve de prueba y hay que repetirlo.
 */
public record CensoDefinitivo(LocalDate desde) {

    public boolean rigeEn(Instant cuando) {
        return !cuando.isBefore(inicio());
    }

    public Instant inicio() {
        return desde.atStartOfDay(Procedencia.COLOMBIA).toInstant();
    }
}
