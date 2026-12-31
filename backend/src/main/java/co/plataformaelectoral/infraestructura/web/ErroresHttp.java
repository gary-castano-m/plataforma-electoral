package co.plataformaelectoral.infraestructura.web;

import org.springframework.http.HttpStatus;
import org.springframework.http.ProblemDetail;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;

import co.plataformaelectoral.dominio.ReglaIncumplida;

/** Traduce las reglas del negocio a códigos HTTP. El dominio no sabe que HTTP existe. */
@RestControllerAdvice
class ErroresHttp {

    @ExceptionHandler
    ProblemDetail reglaIncumplida(ReglaIncumplida error) {
        HttpStatus codigo = switch (error.tipo()) {
            case DATO_INVALIDO -> HttpStatus.BAD_REQUEST;
            case NO_ENCONTRADO -> HttpStatus.NOT_FOUND;
            case CONFLICTO -> HttpStatus.CONFLICT;
        };
        return ProblemDetail.forStatusAndDetail(codigo, error.getMessage());
    }

    @ExceptionHandler
    ProblemDetail accesoNegado(AccesoNegado error) {
        return ProblemDetail.forStatusAndDetail(error.codigo(), error.getMessage());
    }
}
