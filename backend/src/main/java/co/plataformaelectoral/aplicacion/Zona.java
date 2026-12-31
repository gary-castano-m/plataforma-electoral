package co.plataformaelectoral.aplicacion;

/**
 * Un lugar donde se vota. Lo que va {@code null} no limita: solo con el departamento y el municipio es todo el municipio.
 *
 * @param sinLocalidad los puestos del municipio de los que no se sabe la localidad
 */
public record Zona(String departamento, String municipio, String localidad, boolean sinLocalidad, String puesto) {
}
