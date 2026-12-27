package co.plataformaelectoral.aplicacion;

import java.util.List;

/**
 * Una cédula que falta preguntar en la Registraduría. Va una sola vez aunque la hayan traído varios líderes.
 *
 * @param nombres como aparece en las hojas; más de uno si no la escribieron igual
 * @param puestos los que dicen las hojas; vacío si ninguna lo dice
 */
public record PersonaPorConsultar(String cedula, List<String> nombres, List<String> puestos) {
}
