package co.plataformaelectoral.dominio;

import java.text.Normalizer;
import java.time.Instant;
import java.time.LocalDate;
import java.util.Arrays;
import java.util.Locale;
import java.util.Set;
import java.util.UUID;
import java.util.stream.Collectors;

/**
 * Lo que respondió la Registraduría cuando una persona consultó una cédula.
 *
 * <p>La consulta pública dice dónde vota esa cédula, pero no de quién es. Por eso lo único que se puede comparar
 * con la hoja es el puesto, nunca el nombre.
 *
 * @param novedad       lo que dijo la página cuando no la encontró; {@code null} si no explicó nada
 * @param consultadoPor quién resolvió el captcha y vio la respuesta
 */
public record ConsultaCenso(
        UUID campanaId,
        Cedula cedula,
        Resultado resultado,
        String departamento,
        String municipio,
        String puesto,
        String direccion,
        String mesa,
        String novedad,
        String consultadoPor,
        Instant consultadoEn) {

    public enum Resultado {
        EN_CENSO,
        /** El número está equivocado o la persona no está habilitada para votar. */
        FUERA_DEL_CENSO
    }

    public enum Contraste {
        COINCIDE,
        /** Puede ser un dígito mal leído, que cae en la cédula de otra persona, o alguien que cambió de puesto. */
        DISTINTO,
        /** La hoja no dice el puesto, o lo que dice no alcanza para comparar. */
        SIN_DATO
    }

    /** Hasta este día se puede cambiar de puesto para las elecciones del 31 de octubre de 2027. */
    public static final LocalDate CIERRE_DE_PUESTOS = LocalDate.of(2027, 8, 31);

    /** Palabras que tienen muchos puestos: que coincidan no dice nada. */
    private static final Set<String> COMUNES = Set.of(
            "colegio", "escuela", "institucion", "institucional", "educativa", "educativo", "inst", "ie", "sede",
            "centro", "puesto", "universidad", "san", "santa", "de", "del", "la", "las", "el", "los", "y", "no");

    public static ConsultaCenso nueva(
            UUID campanaId, String cedula, Resultado resultado, String departamento, String municipio, String puesto,
            String direccion, String mesa, String novedad, String consultadoPor, Instant ahora) {
        boolean enCenso = resultado == Resultado.EN_CENSO;
        ConsultaCenso consulta = new ConsultaCenso(
                campanaId, Cedula.de(cedula), resultado,
                enCenso ? Textos.opcional(departamento) : null, enCenso ? Textos.opcional(municipio) : null,
                enCenso ? Textos.opcional(puesto) : null, enCenso ? Textos.opcional(direccion) : null,
                enCenso ? Textos.opcional(mesa) : null, enCenso ? null : Textos.opcional(novedad),
                Textos.nombreObligatorio(consultadoPor, "de quien consultó"), ahora);
        if (enCenso && (consulta.puesto == null || consulta.municipio == null || consulta.departamento == null)) {
            throw ReglaIncumplida.datoInvalido("Si está en el censo, faltan el departamento, el municipio o el puesto donde vota.");
        }
        return consulta;
    }

    /** Lo que se consulta antes del cierre sirve de prueba: la persona todavía puede cambiar de puesto. */
    public boolean esProvisional() {
        return !yaCerro(consultadoEn);
    }

    public static boolean yaCerro(Instant cuando) {
        return LocalDate.ofInstant(cuando, Procedencia.COLOMBIA).isAfter(CIERRE_DE_PUESTOS);
    }

    /** Coinciden si al menos la mitad de las palabras propias que dice la hoja están en el puesto oficial. */
    public Contraste contrastar(String puestoReportado) {
        Set<String> enLaHoja = palabrasPropias(puestoReportado);
        if (resultado != Resultado.EN_CENSO || enLaHoja.isEmpty()) {
            return Contraste.SIN_DATO;
        }
        Set<String> oficiales = palabrasPropias(puesto);
        long iguales = enLaHoja.stream().filter(oficiales::contains).count();
        return iguales * 2 >= enLaHoja.size() ? Contraste.COINCIDE : Contraste.DISTINTO;
    }

    private static Set<String> palabrasPropias(String texto) {
        String sinTildes = Normalizer.normalize(Textos.limpiar(texto), Normalizer.Form.NFD).replaceAll("\\p{M}", "");
        return Arrays.stream(sinTildes.toLowerCase(Locale.ROOT).replace(".", "").split("[^a-z0-9]+"))
                .filter(palabra -> !palabra.isEmpty() && !COMUNES.contains(palabra))
                .collect(Collectors.toSet());
    }
}
