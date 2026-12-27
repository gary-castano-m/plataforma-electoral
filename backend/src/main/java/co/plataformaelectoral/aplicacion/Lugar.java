package co.plataformaelectoral.aplicacion;

import java.time.Instant;
import java.time.LocalDate;
import java.time.format.DateTimeFormatter;

import co.plataformaelectoral.dominio.Procedencia;

/** Escribe de dónde salió un registro, para que alguien pueda ir a buscarlo en el papel. */
final class Lugar {

    private static final DateTimeFormatter DIA = DateTimeFormatter.ofPattern("dd/MM/yyyy");

    private Lugar() {
    }

    /** "21/12/2026" */
    static String dia(Instant cuando) {
        return dia(LocalDate.ofInstant(cuando, Procedencia.COLOMBIA));
    }

    static String dia(LocalDate dia) {
        return dia.format(DIA);
    }

    /** "21/12/2026 (lunes.pdf, hoja 2, renglón 5)" */
    static String conFecha(Procedencia p) {
        String dia = p.entregadoEl().format(DIA);
        if (p.archivo() == null) {
            return dia;
        }
        return dia + " (" + p.archivo()
                + (p.hoja() == null ? "" : ", hoja " + p.hoja())
                + (p.renglon() == null ? "" : ", renglón " + p.renglon()) + ")";
    }
}
