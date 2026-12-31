package co.plataformaelectoral.infraestructura.web;

import java.lang.annotation.ElementType;
import java.lang.annotation.Retention;
import java.lang.annotation.RetentionPolicy;
import java.lang.annotation.Target;

import co.plataformaelectoral.dominio.Permiso;

/**
 * Qué permiso hace falta para una operación. Lo hace cumplir la {@link Porteria}. Si a una operación nueva se le olvida,
 * queda cerrada para todos: es mejor que falle a que quede abierta sin que nadie se dé cuenta.
 */
@Target(ElementType.METHOD)
@Retention(RetentionPolicy.RUNTIME)
@interface Exige {

    Permiso value();

    /** Cómo queda en el libro de quién hizo qué: "Descartó un registro". Vacío si no se anota, como al mirar. */
    String anota() default "";
}
