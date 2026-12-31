package co.plataformaelectoral.aplicacion.puertos;

/** Puerto de salida: convierte una contraseña en algo que se puede guardar y del que no se puede devolver. */
public interface Cifrado {

    String cifrar(String clave);

    boolean coincide(String clave, String cifrada);
}
