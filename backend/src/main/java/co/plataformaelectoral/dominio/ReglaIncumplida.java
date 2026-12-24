package co.plataformaelectoral.dominio;

/** Lo que se pidió va contra una regla del negocio. El mensaje es para la persona que usa el sistema. */
public class ReglaIncumplida extends RuntimeException {

    public enum Tipo {
        /** El dato está mal escrito o le falta algo. */
        DATO_INVALIDO,
        /** Lo que se busca no existe en esta campaña. */
        NO_ENCONTRADO,
        /** El dato está bien, pero choca con lo que ya hay. */
        CONFLICTO
    }

    private final Tipo tipo;

    private ReglaIncumplida(Tipo tipo, String mensaje) {
        super(mensaje);
        this.tipo = tipo;
    }

    public static ReglaIncumplida datoInvalido(String mensaje) {
        return new ReglaIncumplida(Tipo.DATO_INVALIDO, mensaje);
    }

    public static ReglaIncumplida noEncontrado(String mensaje) {
        return new ReglaIncumplida(Tipo.NO_ENCONTRADO, mensaje);
    }

    public static ReglaIncumplida conflicto(String mensaje) {
        return new ReglaIncumplida(Tipo.CONFLICTO, mensaje);
    }

    public Tipo tipo() {
        return tipo;
    }
}
