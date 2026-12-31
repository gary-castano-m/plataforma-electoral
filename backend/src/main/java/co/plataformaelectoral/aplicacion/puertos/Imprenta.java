package co.plataformaelectoral.aplicacion.puertos;

import co.plataformaelectoral.aplicacion.Reporte;

/** Puerto de salida: convierte un reporte en un archivo PDF. */
public interface Imprenta {

    byte[] imprimir(Reporte reporte);
}
