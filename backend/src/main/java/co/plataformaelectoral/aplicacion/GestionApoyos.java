package co.plataformaelectoral.aplicacion;

import java.time.Clock;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.function.UnaryOperator;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import co.plataformaelectoral.aplicacion.puertos.Apoyos;
import co.plataformaelectoral.dominio.Apoyo;
import co.plataformaelectoral.dominio.Lider;
import co.plataformaelectoral.dominio.Origen;
import co.plataformaelectoral.dominio.ReglaIncumplida;

@Service
@Transactional
public class GestionApoyos {

    private static final Totales SIN_REGISTROS = new Totales(0, 0, 0, 0, 0);

    private final GestionCampanas campanas;
    private final GestionLideres lideres;
    private final Apoyos apoyos;
    private final Clock reloj;

    public GestionApoyos(GestionCampanas campanas, GestionLideres lideres, Apoyos apoyos, Clock reloj) {
        this.campanas = campanas;
        this.lideres = lideres;
        this.apoyos = apoyos;
        this.reloj = reloj;
    }

    public ApoyoConsultado registrar(UUID campanaId, UUID liderId, String cedula, String nombre, Origen origen) {
        campanas.exigirActiva(campanaId);
        Lider lider = lideres.buscar(campanaId, liderId);
        Apoyo apoyo = Apoyo.nuevo(lider, cedula, nombre, origen, reloj.instant());
        apoyos.guardar(apoyo);
        return apoyos.consultar(campanaId, apoyo.id());
    }

    public ApoyoConsultado confirmar(UUID campanaId, UUID id, String cedula, String nombre) {
        return revisar(campanaId, id, apoyo -> apoyo.confirmar(cedula, nombre, reloj.instant()));
    }

    public ApoyoConsultado descartar(UUID campanaId, UUID id) {
        return revisar(campanaId, id, apoyo -> apoyo.descartar(reloj.instant()));
    }

    @Transactional(readOnly = true)
    public List<ApoyoConsultado> listar(UUID campanaId, FiltroApoyos filtro) {
        campanas.exigirQueExista(campanaId);
        return apoyos.listar(campanaId, filtro);
    }

    @Transactional(readOnly = true)
    public List<ResumenLider> resumirPorLider(UUID campanaId) {
        List<Lider> todos = lideres.listar(campanaId);
        Map<UUID, Totales> propios = apoyos.totalesPorLider(campanaId);
        return todos.stream().map(lider -> {
            Totales propio = propios.getOrDefault(lider.id(), SIN_REGISTROS);
            Totales conSublideres = todos.stream()
                    .filter(otro -> lider.id().equals(otro.liderPadreId()))
                    .map(sublider -> propios.getOrDefault(sublider.id(), SIN_REGISTROS))
                    .reduce(propio, Totales::mas);
            return new ResumenLider(lider.id(), lider.nombre(), lider.liderPadreId(), propio, conSublideres);
        }).toList();
    }

    private ApoyoConsultado revisar(UUID campanaId, UUID id, UnaryOperator<Apoyo> decision) {
        campanas.exigirActiva(campanaId);
        Apoyo apoyo = apoyos.buscar(campanaId, id)
                .orElseThrow(() -> ReglaIncumplida.noEncontrado("No existe ese apoyo en esta campaña."));
        apoyos.guardarRevision(decision.apply(apoyo));
        return apoyos.consultar(campanaId, id);
    }
}
