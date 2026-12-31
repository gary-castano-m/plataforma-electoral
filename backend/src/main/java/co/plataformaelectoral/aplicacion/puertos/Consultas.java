package co.plataformaelectoral.aplicacion.puertos;

import java.time.Instant;
import java.util.List;
import java.util.UUID;

import co.plataformaelectoral.aplicacion.PersonaPorConsultar;
import co.plataformaelectoral.dominio.ConsultaCenso;

/** Puerto de salida: lo que se le ha preguntado a la Registraduría. */
public interface Consultas {

    /** Reemplaza la que hubiera de esa cédula. */
    void guardar(ConsultaCenso consulta);

    /**
     * Lleva la misma respuesta a las otras campañas que tienen a esa persona por el mismo listado. Dónde vota alguien no
     * depende del candidato: así el captcha se resuelve una sola vez.
     */
    void compartir(ConsultaCenso consulta);

    /** Al asignar un listado: lo que ya se consultó en una campaña y falta en la otra, solo de esa gente. */
    void copiar(UUID deCampanaId, UUID aCampanaId, UUID aDocumentoId);

    /** Lo que se sabe de alguien que ya no está en la campaña no se guarda. */
    void borrarSinApoyo(UUID campanaId);

    /** Lo reemplaza si ya se había dicho otra. */
    void ubicarPuesto(UUID campanaId, String municipio, String puesto, String localidad);

    /**
     * Las que faltan, en orden de llegada. Solo confirmadas: una dudosa se resuelve antes mirando la hoja.
     *
     * @param desde las consultadas antes de este momento también faltan; {@code null} si todas sirven
     */
    List<PersonaPorConsultar> pendientes(UUID campanaId, int cuantas, Instant desde);
}
