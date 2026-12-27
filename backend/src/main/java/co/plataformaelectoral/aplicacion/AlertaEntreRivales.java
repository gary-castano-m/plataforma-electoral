package co.plataformaelectoral.aplicacion;

import java.time.Instant;
import java.util.List;
import java.util.UUID;

import co.plataformaelectoral.dominio.Territorio;

/**
 * Dos campañas que compiten por la misma elección comparten a un líder, o a la gente que entregaron sus líderes. Es
 * un aviso: no cambia lo que cuenta en ninguna de las dos.
 *
 * <p>Es solo para quien administra la plataforma. Mostrársela a una campaña le revelaría datos de su rival.
 *
 * @param motivo          por qué parece el mismo líder; {@code null} en {@code PERSONAS_EN_COMUN}
 * @param eleccion        {@code null} si a alguna le falta decir a qué cargo aspira: entonces puede que no compitan
 * @param faltaCargo      los nombres de las campañas que no lo han dicho
 * @param personasEnComun cuántas cédulas entregaron los dos
 * @param atendida        ya se miró y desde entonces no ha empeorado
 * @param nota            lo que se anotó al atenderla, aunque después haya vuelto a salir
 */
public record AlertaEntreRivales(
        Tipo tipo, Parecido motivo, Territorio eleccion, List<String> faltaCargo, Aparicion una, Aparicion otra,
        long personasEnComun, boolean atendida, String nota, Instant atendidaEn) {

    /** Del más grave al menos grave: en ese orden se muestran. */
    public enum Tipo {
        /** Tiene el mismo código o la misma cédula en las dos campañas. */
        MISMO_LIDER,
        /** Se parecen, y nadie ha dicho si son la misma persona. */
        POSIBLE_MISMO_LIDER,
        /** Son dos líderes distintos, pero entregaron a la misma gente. */
        PERSONAS_EN_COMUN
    }

    /** @param registros los que entregaron él y todos sus sublíderes, sin los descartados */
    public record Aparicion(UUID campanaId, String campana, UUID liderId, String nombre, long registros) {

        private String conRegistros() {
            return registros + (registros == 1 ? " registro" : " registros") + " en \"" + campana + "\"";
        }

        private String conCampana() {
            return nombre + " (\"" + campana + "\")";
        }
    }

    public String explicacion() {
        String enLasDos = una.nombre() + " está en dos campañas" + paraQue() + ". Con su gente entregó "
                + una.conRegistros() + " y " + otra.conRegistros() + ".";
        String repetidas = personasEnComun == 0 ? "" : " En las dos entregó " + personas() + ".";
        return switch (tipo) {
            case MISMO_LIDER -> enLasDos + repetidas;
            case POSIBLE_MISMO_LIDER -> "Posible: " + enLasDos + repetidas
                    + " " + motivo.explicacion(una.nombre(), otra.nombre()) + " Di si es la misma persona.";
            case PERSONAS_EN_COMUN -> una.conCampana() + " y " + otra.conCampana() + " entregaron " + personas()
                    + " a dos campañas" + paraQue() + ".";
        } + sinCargo();
    }

    private String paraQue() {
        return eleccion == null ? "" : " " + eleccion.enPalabras();
    }

    private String sinCargo() {
        return faltaCargo.isEmpty() ? "" : " No se sabe si compiten: falta decir a qué cargo aspira \""
                + String.join("\" y \"", faltaCargo) + "\".";
    }

    private String personas() {
        return personasEnComun == 1 ? "a la misma persona" : "a " + personasEnComun + " personas iguales";
    }
}
