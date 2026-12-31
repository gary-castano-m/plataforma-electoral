package co.plataformaelectoral.aplicacion;

import java.util.List;

import co.plataformaelectoral.dominio.Apoyo;
import co.plataformaelectoral.dominio.CensoDefinitivo;
import co.plataformaelectoral.dominio.ConsultaCenso;
import co.plataformaelectoral.dominio.Origen;
import co.plataformaelectoral.dominio.Procedencia;
import co.plataformaelectoral.dominio.Territorio;

/**
 * Un apoyo junto con lo que resulta de compararlo con los demás. La situación no se guarda, se calcula al
 * consultar: el registro de un líder pasa de único a repetido cuando otro entrega después a la misma persona.
 *
 * @param entregadoPor el nombre del líder o sublíder que lo entregó
 * @param yaEstabaEn   dónde la había entregado antes este mismo líder, o {@code null} si es la primera vez
 * @param otrosLideres quiénes más entregaron a esta persona, en orden de llegada
 * @param censo        lo que respondió la Registraduría, o {@code null} si falta consultarla
 * @param faltaLocalidad si vota en el municipio de una campaña de edil, pero no se sabe en qué localidad
 * @param localidadSugerida la que dice la lista de puestos para ese caso, por confirmar; {@code null} si no se sabe
 * @param territorio   el de la campaña, o {@code null} si no se ha dicho
 */
public record ApoyoConsultado(
        Apoyo apoyo, String entregadoPor, Situacion situacion, Procedencia yaEstabaEn, List<String> otrosLideres,
        ConsultaCenso censo, boolean faltaLocalidad, String localidadSugerida, Territorio territorio,
        CensoDefinitivo censoDefinitivo) {

    /** Qué pasó con este registro, en palabras. Siempre hay una explicación. */
    public String explicacion() {
        return switch (situacion) {
            case VALIDADO -> "No se repite. " + dondeVota();
            case SIN_VALIDAR -> faltaLocalidad
                    ? "No se repite. " + dondeVota() + " Falta decir en qué localidad queda ese puesto."
                            + (localidadSugerida == null ? "" : " Según la lista de puestos, " + localidadSugerida + ": confírmalo.")
                    : "No se repite. Falta consultarla en la Registraduría.";
            case REPETIDO_PRIMERO -> "Repetida: después también la entregó " + nombres() + ". Cuenta aquí."
                    + (censo == null ? "" : " " + dondeVota());
            case FUERA_DEL_CENSO -> "No cuenta: al consultarla el " + Lugar.dia(censo.consultadoEn())
                    + ", la Registraduría no la encontró en el censo"
                    + (censo.novedad() == null ? "." : " (\"" + censo.novedad() + "\").")
                    + " El número está equivocado o esa persona no puede votar." + mirarLaHoja();
            case FUERA_DEL_TERRITORIO -> "No cuenta: la campaña es " + territorio.enPalabras()
                    + " y esta persona vota en otra parte. " + dondeVota() + mirarLaHoja();
            case REPETIDO_DESPUES -> "Repetida: también está en el listado de " + nombres()
                    + ". No cuenta aquí, porque otro líder la entregó primero.";
            case DUPLICADO_PROPIO -> "Duplicado: " + entregadoPor + " ya la había entregado el "
                    + Lugar.conFecha(yaEstabaEn) + ". No suma otra vez.";
            case POR_REVISAR -> "Todavía no cuenta: " + loQueFalta();
            case MAL_ESCRITA -> "No cuenta: la cédula está mal escrita en la hoja. " + apoyo.cedulaMalEscrita() + " "
                    + apoyo.defectoDeLaCedula() + ". Se puede corregir si el líder da el número correcto.";
            case DESCARTADO -> "No cuenta: se descartó"
                    + (apoyo.motivoDescarte() == null ? "." : " por este motivo: " + apoyo.motivoDescarte());
        };
    }

    /**
     * Lo mismo que {@link #explicacion()}, en corto, para una tabla.
     *
     * @param interno si puede decir quiénes son los otros líderes; {@code false} cuando el papel se le muestra a uno de ellos
     */
    String resultado(boolean interno) {
        return switch (situacion) {
            case VALIDADO, FUERA_DEL_TERRITORIO -> dondeVotaEnCorto();
            case SIN_VALIDAR -> faltaLocalidad
                    ? dondeVotaEnCorto() + " Falta saber en qué localidad queda ese puesto."
                    : "Falta consultarla en la Registraduría.";
            case REPETIDO_PRIMERO -> (interno ? "También la entregó después " + nombres() + "."
                    : "Otro líder también la entregó, pero después.")
                    + (censo == null ? " Falta consultarla en la Registraduría." : " " + dondeVotaEnCorto());
            case REPETIDO_DESPUES -> interno
                    // Vienen en orden de llegada: el primero es a quien le cuenta.
                    ? "Le cuenta a " + otrosLideres.getFirst() + ", que la entregó antes."
                    : "Otro líder la había entregado antes.";
            case DUPLICADO_PROPIO -> "Ya venía en la entrega del " + Lugar.conFecha(yaEstabaEn) + ".";
            case FUERA_DEL_CENSO -> (censo.novedad() == null ? "No aparece en el censo." : "\"" + censo.novedad() + "\".")
                    + consultada();
            case POR_REVISAR -> conMayuscula(loQueFalta());
            case MAL_ESCRITA -> conMayuscula(apoyo.defectoDeLaCedula()) + ".";
            case DESCARTADO -> apoyo.motivoDescarte() == null ? "Sin motivo anotado." : apoyo.motivoDescarte();
        };
    }

    private String dondeVotaEnCorto() {
        return "Vota en " + censo.municipio() + " (" + censo.departamento() + "), " + censo.puesto()
                + (censo.mesa() == null ? "" : ", mesa " + censo.mesa()) + "."
                + (contraste() == ConsultaCenso.Contraste.DISTINTO
                        ? " La hoja dice \"" + apoyo.puestoReportado() + "\"." : "")
                + consultada();
    }

    private String consultada() {
        return " Consultada el " + Lugar.dia(censo.consultadoEn()) + ".";
    }

    private static String conMayuscula(String texto) {
        return texto.substring(0, 1).toUpperCase() + texto.substring(1);
    }

    /** Si el puesto de la hoja y el oficial son el mismo. {@code null} mientras no se haya consultado. */
    public ConsultaCenso.Contraste contraste() {
        return censo == null ? null : censo.contrastar(apoyo.puestoReportado());
    }

    /** Un solo dígito mal leído es la cédula de otra persona: antes de descontársela al líder hay que descartarlo. */
    private String mirarLaHoja() {
        return apoyo.origen() == Origen.FOTO
                ? " Como se leyó de una foto, compara antes el número con el de la hoja." : "";
    }

    /** Se consultó antes del censo definitivo: hay que repetirla. */
    public boolean esProvisional() {
        return censo != null && !censoDefinitivo.rigeEn(censo.consultadoEn());
    }

    private String dondeVota() {
        String donde = "En el censo: vota en " + censo.puesto() + ", " + censo.municipio()
                + " (" + censo.departamento() + ")"
                + (censo.mesa() == null ? "" : ", mesa " + censo.mesa())
                + ". Consultada el " + Lugar.dia(censo.consultadoEn())
                + (esProvisional()
                        ? "; es provisional, porque los cambios de puesto entran al censo el "
                                + Lugar.dia(censoDefinitivo.desde()) + "."
                        : ".");
        return donde + switch (contraste()) {
            case COINCIDE -> " Es el mismo puesto que dice la hoja.";
            case DISTINTO -> " Ojo: la hoja dice \"" + apoyo.puestoReportado() + "\". Mira si un dígito de la cédula "
                    + "se leyó mal; si está bien, la persona cambió de puesto.";
            case SIN_DATO -> "";
        };
    }

    private String loQueFalta() {
        if (apoyo.motivoRevision() != null) {
            return "una persona debe mirar la hoja. Motivo: " + apoyo.motivoRevision() + ".";
        }
        if (apoyo.cedula() == null) {
            return "lo que se leyó no tiene forma de cédula y una persona debe corregirlo.";
        }
        if (apoyo.nombre() == null) {
            return "no se alcanzó a leer el nombre y una persona debe escribirlo.";
        }
        return "la leyó una máquina y una persona debe confirmarla.";
    }

    private String nombres() {
        return String.join(", ", otrosLideres);
    }
}
