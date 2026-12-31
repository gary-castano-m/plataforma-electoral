package co.plataformaelectoral.aplicacion.puertos;

import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;

import co.plataformaelectoral.aplicacion.ApoyoConsultado;
import co.plataformaelectoral.aplicacion.CalidadDeEntrega;
import co.plataformaelectoral.aplicacion.FiltroApoyos;
import co.plataformaelectoral.aplicacion.HojaRepetida;
import co.plataformaelectoral.aplicacion.Totales;
import co.plataformaelectoral.aplicacion.VotosEnPuesto;
import co.plataformaelectoral.dominio.Apoyo;
import co.plataformaelectoral.dominio.Cedula;
import co.plataformaelectoral.dominio.EstadoApoyo;

/**
 * Puerto de salida. Toda búsqueda pide la campaña, para que una no pueda ver los apoyos de otra. La única que mira otras
 * es {@link #delMismoRenglon}.
 */
public interface Apoyos {

    void guardar(Apoyo apoyo);

    /**
     * Guarda el resultado de una revisión.
     *
     * @param antes cómo estaba. Si ya no está así, otra persona lo revisó primero y falla con un conflicto
     */
    void guardarRevision(Apoyo apoyo, EstadoApoyo antes);

    /** Los que ya estaban descartados conservan su motivo. */
    void descartarLosDelDocumento(UUID campanaId, UUID documentoId, String motivo, Instant ahora);

    Optional<Apoyo> buscar(UUID campanaId, UUID id);

    /** Todos los que salieron de un documento, en el orden de la hoja. */
    List<Apoyo> delDocumento(UUID campanaId, UUID documentoId);

    /** Los que salieron del mismo renglón de papel, en las otras campañas a las que se asignó el listado. */
    List<Apoyo> delMismoRenglon(Apoyo apoyo);

    /** El apoyo ya comparado con los demás de la campaña. */
    ApoyoConsultado consultar(UUID campanaId, UUID id);

    /** Todos los confirmados de esa persona, de cualquier líder y en orden de llegada. */
    List<ApoyoConsultado> consultarConfirmados(UUID campanaId, Cedula cedula);

    List<ApoyoConsultado> listar(UUID campanaId, FiltroApoyos filtro);

    /** Lo que entregó cada líder directamente. Quien no ha entregado nada no aparece. */
    Map<UUID, Totales> totalesPorLider(UUID campanaId);

    /** La calidad de lo que entregó cada líder directamente, día por día y del primero al último. */
    Map<UUID, List<CalidadDeEntrega>> calidadPorLider(UUID campanaId);

    /** Dónde vota la gente que trajeron estos líderes, según la Registraduría. Los puestos con más personas, primero. */
    List<VotosEnPuesto> dondeVotan(UUID campanaId, Set<UUID> lideres);

    /**
     * Las hojas en las que casi todas las personas ya estaban juntas en otra hoja del mismo líder.
     * El criterio es el de la decisión 0009, igual que en el extractor.
     */
    List<HojaRepetida> hojasRepetidas(UUID campanaId, Set<UUID> lideres);

    /** De los repetidos que no le cuentan a cada uno de estos líderes: a quién le cuentan, y cuántos. */
    Map<UUID, Map<String, Long>> aQuienLeCuentanLosRepetidos(UUID campanaId, Set<UUID> lideres);

    /** De los que entregó cada uno y votan fuera del territorio: en qué lugar, y cuántos. */
    Map<UUID, Map<String, Long>> dondeVotanLosDeAfuera(UUID campanaId, Set<UUID> lideres);

    /** Por qué se descartaron los de cada uno, y cuántos por cada motivo. */
    Map<UUID, Map<String, Long>> motivosDeDescarte(UUID campanaId, Set<UUID> lideres);
}
