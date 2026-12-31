package co.plataformaelectoral.aplicacion;

/**
 * Cuánta gente vota en un puesto, según la Registraduría.
 *
 * @param localidad      {@code null} si no se sabe
 * @param segunLaLista   la localidad sale de la lista de puestos y nadie la ha confirmado
 * @param personas       cada una, una sola vez
 * @param cuentan        los registros que le suman a la campaña
 * @param registros      todos, también los repetidos: es lo que muestra el listado al filtrar por este puesto
 */
public record VotosEnPuesto(
        String departamento, String municipio, String localidad, boolean segunLaLista, String puesto,
        long personas, long cuentan, long registros) {
}
