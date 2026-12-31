package co.plataformaelectoral.aplicacion;

import java.util.List;
import java.util.UUID;

import co.plataformaelectoral.dominio.Lider;
import co.plataformaelectoral.dominio.UmbralCalidad;

/** Un líder o sublíder con muchas fallas en lo que entregó él mismo. Es una propuesta: decide una persona. */
public record PorReevaluar(UUID liderId, String nombre, String codigo, double calidad, String motivo) {

    static PorReevaluar de(Lider lider, Calidad calidad, List<CalidadDeEntrega> entregas, UmbralCalidad umbral) {
        return new PorReevaluar(lider.id(), lider.nombre(), lider.codigo().toString(), calidad.porcentaje(),
                "Su calidad es " + Calidad.enPorcentaje(calidad.porcentaje()) + ", por debajo de "
                        + Calidad.enPorcentaje(umbral.minima()) + ". " + calidad.explicacion() + tendencia(entregas)
                        + " Antes de decidir, compara con la hoja los que se leyeron de una foto: un dígito que leamos mal "
                        + "nosotros también queda fuera del censo.");
    }

    private static String tendencia(List<CalidadDeEntrega> entregas) {
        List<CalidadDeEntrega> medidas = entregas.stream().filter(e -> e.calidad().porcentaje() != null).toList();
        if (medidas.size() < 2) {
            return "";
        }
        CalidadDeEntrega ultima = medidas.getLast();
        CalidadDeEntrega anterior = medidas.get(medidas.size() - 2);
        int cambio = Double.compare(ultima.calidad().porcentaje(), anterior.calidad().porcentaje());
        return " En la entrega del " + Lugar.dia(ultima.entregadoEl())
                + (cambio > 0 ? " mejoró: " : cambio < 0 ? " bajó: " : " siguió igual: ")
                + Calidad.enPorcentaje(ultima.calidad().porcentaje()) + ", y en la del " + Lugar.dia(anterior.entregadoEl())
                + " fue " + Calidad.enPorcentaje(anterior.calidad().porcentaje()) + ".";
    }
}
