package co.plataformaelectoral.aplicacion;

import java.time.Clock;
import java.time.Instant;
import java.util.List;
import java.util.UUID;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import co.plataformaelectoral.aplicacion.puertos.Apoyos;
import co.plataformaelectoral.aplicacion.puertos.Consultas;
import co.plataformaelectoral.dominio.CensoDefinitivo;
import co.plataformaelectoral.dominio.ConsultaCenso;
import co.plataformaelectoral.dominio.ReglaIncumplida;

/** La única puerta por la que entra una respuesta de la Registraduría, venga del programa o de donde sea. */
@Service
@Transactional
public class GestionValidacion {

    private final GestionCampanas campanas;
    private final Apoyos apoyos;
    private final Consultas consultas;
    private final CensoDefinitivo censoDefinitivo;
    private final Clock reloj;

    public GestionValidacion(GestionCampanas campanas, Apoyos apoyos, Consultas consultas,
            CensoDefinitivo censoDefinitivo, Clock reloj) {
        this.campanas = campanas;
        this.apoyos = apoyos;
        this.consultas = consultas;
        this.censoDefinitivo = censoDefinitivo;
        this.reloj = reloj;
    }

    /** Con el censo definitivo, las consultadas antes vuelven a faltar: es la validación definitiva. */
    @Transactional(readOnly = true)
    public List<PersonaPorConsultar> pendientes(UUID campanaId, int cuantas) {
        campanas.exigirTerritorio(campanaId);
        Instant desde = censoDefinitivo.rigeEn(reloj.instant()) ? censoDefinitivo.inicio() : null;
        return consultas.pendientes(campanaId, cuantas, desde);
    }

    /** Devuelve cómo quedaron los registros de esa persona. */
    public List<ApoyoConsultado> registrar(UUID campanaId, Respuesta respuesta) {
        campanas.exigirActiva(campanaId);
        campanas.exigirTerritorio(campanaId);
        ConsultaCenso consulta = ConsultaCenso.nueva(
                campanaId, respuesta.cedula(), respuesta.resultado(), respuesta.departamento(), respuesta.municipio(),
                respuesta.puesto(), respuesta.direccion(), respuesta.mesa(), respuesta.novedad(),
                respuesta.consultadoPor(), reloj.instant());
        // Solo se guarda lo de personas que alguien entregó: esto no es para juntar un censo propio.
        if (apoyos.consultarConfirmados(campanaId, consulta.cedula()).isEmpty()) {
            throw ReglaIncumplida.noEncontrado("Esa cédula no está entre las confirmadas de esta campaña.");
        }
        consultas.guardar(consulta);
        consultas.compartir(consulta);
        return apoyos.consultarConfirmados(campanaId, consulta.cedula());
    }

    /** En una campaña de edil: en qué localidad queda un puesto. Se dice una vez por puesto. */
    public void ubicarPuesto(UUID campanaId, String municipio, String puesto, String localidad) {
        campanas.exigirActiva(campanaId);
        consultas.ubicarPuesto(campanaId, municipio, puesto, localidad);
    }

    public record Respuesta(
            String cedula, ConsultaCenso.Resultado resultado, String departamento, String municipio, String puesto,
            String direccion, String mesa, String novedad, String consultadoPor) {
    }
}
