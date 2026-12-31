package co.plataformaelectoral.infraestructura.web;

import org.springframework.http.HttpStatus;

/** No se sabe quién pide (401), o se sabe y no puede (403). El mensaje es para la persona. */
class AccesoNegado extends RuntimeException {

    private final HttpStatus codigo;

    AccesoNegado(HttpStatus codigo, String mensaje) {
        super(mensaje);
        this.codigo = codigo;
    }

    HttpStatus codigo() {
        return codigo;
    }
}
