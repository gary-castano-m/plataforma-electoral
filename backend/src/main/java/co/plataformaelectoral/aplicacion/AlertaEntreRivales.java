package co.plataformaelectoral.aplicacion;

import java.time.Instant;
import java.util.UUID;

import co.plataformaelectoral.dominio.Territorio;

/**
 * Dos campañas que compiten por la misma elección comparten a un líder, o a la gente que entregaron sus líderes. Es
 * un aviso: no cambia lo que cuenta en ninguna de las dos.
 *
 * <p>Es solo para quien administra la plataforma. Mostrársela a una campaña le revelaría datos de su rival.
 *
 * @param personasEnComun cuántas cédulas entregaron los dos
 * @param atendida        ya se miró y desde entonces no ha empeorado
 * @param nota            lo que se anotó al atenderla, aunque después haya vuelto a salir
 */
public record AlertaEntreRivales(
        Tipo tipo, Territorio eleccion, Aparicion una, Aparicion otra, long personasEnComun, boolean atendida,
        String nota, Instant atendidaEn) {

    /** Del más grave al menos grave: en ese orden se muestran. */
    public enum Tipo {
        /** Tiene la misma cédula en las dos campañas. */
        MISMO_LIDER,
        /** Solo coincide el nombre: a alguno le falta la cédula. */
        POSIBLE_MISMO_LIDER,
        /** Son dos líderes distintos, pero entregaron a la misma gente. */
        PERSONAS_EN_COMUN
    }

    /** @param registros los que entregó directamente, sin los descartados */
    public record Aparicion(UUID campanaId, String campana, UUID liderId, String nombre, long registros) {

        private String conCampana() {
            return nombre + " (\"" + campana + "\")";
        }
    }

    public String explicacion() {
        String enLasDos = una.nombre() + " está en dos campañas " + eleccion.enPalabras() + ", con " + una.registros()
                + " registros en \"" + una.campana() + "\" y " + otra.registros() + " en \"" + otra.campana() + "\".";
        String repetidas = personasEnComun == 0 ? "" : " En las dos entregó " + personas() + ".";
        return switch (tipo) {
            case MISMO_LIDER -> enLasDos + repetidas;
            case POSIBLE_MISMO_LIDER -> "Posible: " + enLasDos + repetidas
                    + " Solo coincide el nombre; para confirmarlo, anota la cédula del líder en las dos.";
            case PERSONAS_EN_COMUN -> una.conCampana() + " y " + otra.conCampana() + " entregaron " + personas()
                    + " a dos campañas " + eleccion.enPalabras() + ".";
        };
    }

    private String personas() {
        return personasEnComun == 1 ? "a la misma persona" : "a " + personasEnComun + " personas iguales";
    }
}
