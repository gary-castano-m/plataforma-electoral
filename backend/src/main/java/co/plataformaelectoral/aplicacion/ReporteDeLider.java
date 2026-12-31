package co.plataformaelectoral.aplicacion;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;

import co.plataformaelectoral.dominio.Campana;
import co.plataformaelectoral.dominio.Procedencia;

/**
 * Lo que entregó un líder, registro por registro, para responderle si pregunta por qué no le cuenta alguien. Lleva nombres
 * y cédulas, y se le muestra a él: por eso no nombra a los otros líderes.
 *
 * @param provisionalHasta el día en que hay que repetir lo ya consultado, o {@code null} si no hace falta
 * @param secciones        una por cada resultado que tenga registros; primero lo que no cuenta
 */
public record ReporteDeLider(
        Campana campana, String lider, LocalDateTime generado, LocalDate provisionalHasta, Totales totales,
        Calidad calidad, Explicacion explicacion, List<Seccion> secciones) {

    public record Seccion(Situacion situacion, List<Registro> registros) {
    }

    /**
     * @param cedula    si no se sabe bien cuál es, como está en la hoja
     * @param nombre    igual que la cédula
     * @param resultado qué dio la revisión de este registro
     * @param lugar     dónde está en el papel
     */
    public record Registro(String cedula, String nombre, String resultado, Procedencia lugar) {

        static Registro de(ApoyoConsultado consultado) {
            var apoyo = consultado.apoyo();
            return new Registro(
                    consultado.situacion() == Situacion.MAL_ESCRITA ? apoyo.cedulaMalEscrita()
                            : apoyo.cedula() == null ? apoyo.cedulaLeida() : apoyo.cedula().numero(),
                    apoyo.nombre() == null ? apoyo.nombreLeido() : apoyo.nombre(),
                    consultado.resultadoParaElLider(), apoyo.procedencia());
        }
    }
}
