package co.plataformaelectoral.aplicacion;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;
import java.util.UUID;

import co.plataformaelectoral.dominio.Campana;

/**
 * Lo que se le entrega a un candidato: cuántos cuentan, por líder, y por qué no cuentan los demás. Lleva totales y motivos,
 * no el listado de personas: un PDF se reenvía fácil, y nadie sabe a dónde llega.
 *
 * @param alcance          de quién es: "Toda la campaña", "Grupo Nueva Generación"
 * @param esDeToda         si es de toda la campaña y no de una parte
 * @param generado         la hora de Colombia en que se hizo la cuenta
 * @param provisionalHasta el día en que hay que repetir lo ya consultado, o {@code null} si no hace falta
 * @param renglones        los líderes y grupos, en el orden en que se leen
 * @param detalles         solo los líderes a los que se les restó algo
 */
public record Reporte(
        Campana campana, String alcance, boolean esDeToda, LocalDateTime generado, LocalDate provisionalHasta, Totales totales,
        Calidad calidad, Explicacion explicacion, List<Renglon> renglones, List<Detalle> detalles) {

    /**
     * @param liderId {@code null} en un grupo
     * @param nivel   0 para lo que va contra el margen; cada sublíder va un nivel más adentro que su líder
     * @param propio  lo que entregó directamente, o {@code null} en un grupo: el grupo no entrega
     * @param calidad la de lo que entregó directamente; en un grupo, la de toda su gente
     * @param conSuGente lo de él y todos los que tiene por debajo, o {@code null} si no tiene a nadie
     */
    public record Renglon(UUID liderId, int nivel, String nombre, Totales propio, Calidad calidad, Totales conSuGente) {

        public boolean esGrupo() {
            return propio == null;
        }
    }

    /** @param lider con el nombre de su líder si es sublíder: puede haber dos que se llamen igual */
    public record Detalle(String lider, Explicacion explicacion) {
    }
}
