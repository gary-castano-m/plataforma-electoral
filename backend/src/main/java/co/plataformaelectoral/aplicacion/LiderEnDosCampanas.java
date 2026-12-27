package co.plataformaelectoral.aplicacion;

import java.util.UUID;

import co.plataformaelectoral.dominio.Territorio;

/**
 * Un líder o sublíder que entregó registros a dos campañas que compiten por la misma elección. Es una alerta sobre
 * el líder: no cambia lo que cuentan sus registros en ninguna de las dos.
 *
 * <p>Es solo para quien administra la plataforma. Mostrársela a una campaña le revelaría datos de su rival.
 */
public record LiderEnDosCampanas(Certeza certeza, Territorio eleccion, Aparicion una, Aparicion otra) {

    public enum Certeza {
        /** Tiene la misma cédula en las dos. */
        SEGURA,
        /** Solo coincide el nombre, y puede ser otra persona: a alguno le falta la cédula. */
        POSIBLE
    }

    /** @param registros los que entregó directamente, sin los descartados */
    public record Aparicion(UUID campanaId, String campana, UUID liderId, String nombre, long registros) {
    }

    public String explicacion() {
        String donde = " en dos campañas " + eleccion.enPalabras() + ": " + una.registros() + " en \"" + una.campana()
                + "\" y " + otra.registros() + " en \"" + otra.campana() + "\".";
        return switch (certeza) {
            case SEGURA -> una.nombre() + " tiene registros" + donde + " Es la misma cédula.";
            case POSIBLE -> "Posible: " + una.nombre() + " tiene registros" + donde
                    + " Solo coincide el nombre; para confirmarlo, anota la cédula del líder en las dos.";
        };
    }
}
