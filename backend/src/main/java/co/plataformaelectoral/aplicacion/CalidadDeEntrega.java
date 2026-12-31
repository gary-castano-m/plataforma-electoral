package co.plataformaelectoral.aplicacion;

import java.time.LocalDate;

/** La calidad de lo que llegó un mismo día: sirve para ver si alguien mejora de una entrega a otra. */
public record CalidadDeEntrega(LocalDate entregadoEl, Calidad calidad) {
}
