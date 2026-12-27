package co.plataformaelectoral.aplicacion.puertos;

import java.util.List;

import co.plataformaelectoral.dominio.PuestoVotacion;

/** Puerto de salida: los puestos de votación de la elección vigente. Son los mismos para todas las campañas. */
public interface Puestos {

    /** De qué elección es la lista, por ejemplo "Territoriales 2023". */
    String eleccionVigente();

    /** @param municipio escrito de cualquiera de sus formas; {@code null} para todos. @param nombre una parte, o {@code null} */
    List<PuestoVotacion> buscar(String municipio, String nombre);
}
