package co.plataformaelectoral.dominio;

/**
 * Lo que viene escrito en un renglón, tal como llegó. Solo el nombre y la cédula son necesarios.
 *
 * @param celular         {@code null} si no lo trae
 * @param puestoReportado dónde dice la persona que vota, o {@code null}. No es el puesto oficial
 */
public record DatosApoyo(String cedula, String nombre, String celular, String puestoReportado) {
}
