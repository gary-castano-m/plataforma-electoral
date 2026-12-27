package co.plataformaelectoral.dominio;

/**
 * Un partido o movimiento que puede avalar candidatos.
 *
 * @param color el que más lo identifica, como {@code #017C3D}, o {@code null} si no se conoce
 * @param nota  algo que conviene saber antes de escogerlo, o {@code null}
 */
public record Partido(String codigo, String nombre, String color, String nota) {
}
