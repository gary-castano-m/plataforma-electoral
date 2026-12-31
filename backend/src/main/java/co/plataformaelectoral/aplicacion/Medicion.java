package co.plataformaelectoral.aplicacion;

import java.util.List;

/**
 * @param entregas de la primera a la última
 * @param puestos  los que más gente tienen, primero
 */
public record Medicion(Calidad calidad, List<CalidadDeEntrega> entregas, List<VotosEnPuesto> puestos) {
}
