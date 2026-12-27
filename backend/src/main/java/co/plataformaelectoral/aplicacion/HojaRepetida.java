package co.plataformaelectoral.aplicacion;

import co.plataformaelectoral.dominio.Procedencia;

/**
 * Una hoja que un líder entregó dos veces.
 *
 * @param hoja      la que no se sumó, sin renglón
 * @param original  la que ya estaba, sin renglón
 * @param registros cuántos no se sumaron
 */
public record HojaRepetida(String lider, Procedencia hoja, Procedencia original, long registros) {
}
