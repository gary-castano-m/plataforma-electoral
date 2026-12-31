package co.plataformaelectoral.aplicacion;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

/**
 * El paso de lo que se entregó a lo que cuenta: {@code entregados} menos todas las {@code restas} da {@code cuentan}.
 *
 * @param archivosRepetidos una frase por cada archivo idéntico a uno anterior; sus registros no están en {@code entregados}
 * @param resumen todo lo anterior en una frase
 */
public record Explicacion(long entregados, List<Resta> restas, long cuentan, List<String> archivosRepetidos, String resumen) {

    /** @param detalle una frase por cada hoja, líder o motivo; vacía si no hay más que decir */
    public record Resta(MotivoResta motivo, long cantidad, String explicacion, List<String> detalle) {
    }

    /**
     * @param hojas          las hojas repetidas de estos líderes
     * @param entregadoAntes quiénes habían entregado antes a las personas repetidas, y cuántas
     * @param descartes      los motivos de descarte, y cuántos registros tiene cada uno
     * @param dondeVotan     los municipios donde votan los que están fuera del territorio, y cuántos en cada uno
     * @param archivos       los que no se leyeron por ser idénticos a otro
     */
    static Explicacion de(
            Totales totales, List<HojaRepetida> hojas, Map<String, Long> entregadoAntes, Map<String, Long> descartes,
            Map<String, Long> dondeVotan, List<ArchivoRepetido> archivos) {
        long enHojas = hojas.stream().mapToLong(HojaRepetida::registros).sum();
        List<Resta> restas = new ArrayList<>();
        agregar(restas, MotivoResta.HOJA_REPETIDA, enHojas,
                hojas.size() == 1
                        ? "Están en 1 hoja que ya se había entregado."
                        : "Están en " + hojas.size() + " hojas que ya se habían entregado.",
                hojas.stream().map(Explicacion::frase).toList());
        agregar(restas, MotivoResta.REGISTRO_REPETIDO, totales.duplicados() - enHojas,
                "El mismo líder ya había entregado a esa persona, en una hoja distinta.", List.of());
        agregar(restas, MotivoResta.OTRO_LIDER_LO_ENTREGO_ANTES, totales.repetidosDespues(),
                "Otro líder entregó primero a esa persona, y le cuenta a él.", conteos(entregadoAntes));
        agregar(restas, MotivoResta.POR_REVISAR, totales.porRevisar(),
                "Todavía no cuentan: falta que una persona los revise.", List.of());
        agregar(restas, MotivoResta.CEDULA_MAL_ESCRITA, totales.malEscritos(),
                "En la hoja está escrito un número que no puede ser una cédula. Cuentan si se corrigen.", List.of());
        agregar(restas, MotivoResta.FUERA_DEL_CENSO, totales.fueraDelCenso(),
                "La Registraduría no las encontró en el censo: el número está equivocado o esa persona no puede votar.",
                List.of());
        agregar(restas, MotivoResta.FUERA_DEL_TERRITORIO, totales.fueraDelTerritorio(),
                "Están en el censo, pero votan donde el candidato no aspira.", conteos(dondeVotan));
        agregar(restas, MotivoResta.DESCARTADO, totales.descartados(),
                "Se descartaron, cada uno con su motivo.", conteos(descartes));
        return new Explicacion(totales.entregados(), restas, totales.cuentan(),
                archivos.stream().map(ArchivoRepetido::explicacion).toList(),
                resumen(totales, restas) + sinLeer(archivos.size()));
    }

    /** Para el papel que se le muestra a un líder: a quién le cuentan los repetidos no es asunto suyo. */
    Explicacion sinNombrarAOtrosLideres() {
        return new Explicacion(entregados, restas.stream()
                .map(r -> r.motivo() == MotivoResta.OTRO_LIDER_LO_ENTREGO_ANTES
                        ? new Resta(r.motivo(), r.cantidad(), r.explicacion(), List.of()) : r)
                .toList(), cuentan, archivosRepetidos, resumen);
    }

    private static void agregar(
            List<Resta> restas, MotivoResta motivo, long cantidad, String explicacion, List<String> detalle) {
        if (cantidad > 0) {
            restas.add(new Resta(motivo, cantidad, explicacion, detalle));
        }
    }

    private static String frase(HojaRepetida h) {
        return "%s: la hoja del %s es la misma del %s. No se sumaron %d.".formatted(
                h.lider(), Lugar.conFecha(h.hoja()), Lugar.conFecha(h.original()), h.registros());
    }

    private static List<String> conteos(Map<String, Long> cantidades) {
        return cantidades.entrySet().stream().map(e -> e.getKey() + ": " + e.getValue()).toList();
    }

    private static String resumen(Totales totales, List<Resta> restas) {
        if (totales.entregados() == 0) {
            return "Todavía no hay registros entregados.";
        }
        String inicio = "Se entregaron " + totales.entregados() + " y cuentan " + totales.cuentan() + ".";
        if (restas.isEmpty()) {
            return inicio + " No hubo que restar ninguno.";
        }
        return inicio + " No cuentan " + (totales.entregados() - totales.cuentan()) + ": "
                + restas.stream().map(r -> r.cantidad() + " " + enCorto(r)).collect(Collectors.joining(", ")) + ".";
    }

    private static String sinLeer(int archivos) {
        return switch (archivos) {
            case 0 -> "";
            case 1 -> " Además, 1 archivo no se leyó porque es idéntico a uno que ya se había entregado.";
            default -> " Además, " + archivos + " archivos no se leyeron porque son idénticos a otros que ya se habían entregado.";
        };
    }

    private static String enCorto(Resta r) {
        return switch (r.motivo()) {
            case HOJA_REPETIDA -> r.detalle().size() == 1
                    ? "de 1 hoja repetida" : "de " + r.detalle().size() + " hojas repetidas";
            case REGISTRO_REPETIDO -> "que el mismo líder ya había entregado en otra hoja";
            case OTRO_LIDER_LO_ENTREGO_ANTES -> "que otro líder entregó antes";
            case POR_REVISAR -> "por revisar";
            case CEDULA_MAL_ESCRITA -> "con la cédula mal escrita en la hoja";
            case FUERA_DEL_CENSO -> "que la Registraduría no encontró en el censo";
            case FUERA_DEL_TERRITORIO -> "que votan fuera del territorio de la campaña";
            case DESCARTADO -> "por descarte";
        };
    }
}
