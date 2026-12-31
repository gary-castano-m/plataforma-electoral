package co.plataformaelectoral.aplicacion.puertos;

import co.plataformaelectoral.aplicacion.Reporte;
import co.plataformaelectoral.aplicacion.ReporteDeLider;
import co.plataformaelectoral.aplicacion.ReporteDetallado;

/** Puerto de salida: convierte un reporte en un archivo PDF. */
public interface Imprenta {

    byte[] imprimir(Reporte reporte);

    byte[] imprimir(ReporteDeLider reporte);

    byte[] imprimir(ReporteDetallado reporte);
}
