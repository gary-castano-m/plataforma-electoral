package co.plataformaelectoral.infraestructura.persistencia;

import java.sql.ResultSet;
import java.sql.SQLException;
import java.time.Instant;
import java.time.OffsetDateTime;
import java.time.ZoneOffset;

/** El dominio usa Instant; el driver de PostgreSQL espera OffsetDateTime. */
final class Fechas {

    private Fechas() {
    }

    static OffsetDateTime aBaseDeDatos(Instant instante) {
        return instante == null ? null : instante.atOffset(ZoneOffset.UTC);
    }

    static Instant leer(ResultSet fila, String columna) throws SQLException {
        OffsetDateTime fecha = fila.getObject(columna, OffsetDateTime.class);
        return fecha == null ? null : fecha.toInstant();
    }
}
