package co.plataformaelectoral.aplicacion;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;

import co.plataformaelectoral.dominio.Campana;
import co.plataformaelectoral.dominio.Procedencia;

/**
 * Lo que entregó un líder, para responderle si pregunta por qué no le cuenta alguien. Lleva nombres
 * y cédulas, y se le muestra a él: por eso no nombra a los otros líderes.
 *
 * @param provisionalHasta el día en que hay que repetir lo ya consultado, o {@code null} si no hace falta
 */
public record ReporteDeLider(
        Campana campana, String lider, LocalDateTime generado, LocalDate provisionalHasta, Totales totales,
        Calidad calidad, Explicacion explicacion, Detalle detalle) {

    /**
     * @param secciones una por cada resultado que vaya cédula por cédula; primero lo que no cuenta
     * @param puestos   dónde votan los que cuentan, cuando no van cédula por cédula; primero el que tiene más
     */
    public record Detalle(List<Seccion> secciones, List<Puesto> puestos) {

        boolean estaVacio() {
            return secciones.isEmpty() && puestos.isEmpty();
        }
    }

    /** @param nombre {@code null}, igual que el municipio, si falta consultarlos en la Registraduría */
    public record Puesto(String nombre, String municipio, long cantidad) {
    }

    public record Seccion(Situacion situacion, List<Registro> registros) {
    }

    /**
     * @param cedula    si no se sabe bien cuál es, como está en la hoja
     * @param nombre    igual que la cédula
     * @param resultado qué dio la revisión de este registro
     * @param lugar     dónde está en el papel
     */
    public record Registro(String cedula, String nombre, String resultado, Procedencia lugar) {

        /** @param interno si puede decir quiénes son los otros líderes que entregaron a la misma persona */
        static Registro de(ApoyoConsultado consultado, boolean interno) {
            var apoyo = consultado.apoyo();
            return new Registro(
                    consultado.situacion() == Situacion.MAL_ESCRITA ? apoyo.cedulaMalEscrita()
                            : apoyo.cedula() == null ? apoyo.cedulaLeida() : apoyo.cedula().numero(),
                    apoyo.nombre() == null ? apoyo.nombreLeido() : apoyo.nombre(),
                    consultado.resultado(interno), apoyo.procedencia());
        }
    }
}
