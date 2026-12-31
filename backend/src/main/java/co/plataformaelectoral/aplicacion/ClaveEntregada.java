package co.plataformaelectoral.aplicacion;

import co.plataformaelectoral.dominio.Usuario;

/** Una contraseña temporal recién hecha. Es la única vez que se puede ver: después solo queda cifrada. */
public record ClaveEntregada(Usuario usuario, String clave) {

    /** Sin la clave, para que no termine en un registro por descuido. */
    @Override
    public String toString() {
        return "ClaveEntregada[" + usuario.usuario() + "]";
    }
}
