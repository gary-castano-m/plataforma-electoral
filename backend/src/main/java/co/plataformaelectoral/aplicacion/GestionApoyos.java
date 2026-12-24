package co.plataformaelectoral.aplicacion;

import java.time.Clock;
import java.util.List;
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

    public Apoyo registrar(UUID campanaId, UUID liderId, String cedula, String nombre, Origen origen) {
        campanas.exigirActiva(campanaId);
        Lider lider = lideres.buscar(campanaId, liderId);
        Apoyo apoyo = Apoyo.nuevo(lider, cedula, nombre, origen, reloj.instant());
        apoyos.guardar(apoyo);
        return apoyo;
    }

    public Apoyo confirmar(UUID campanaId, UUID id, String cedula, String nombre) {
        return revisar(campanaId, id, apoyo -> apoyo.confirmar(cedula, nombre, reloj.instant()));
    }

    public Apoyo descartar(UUID campanaId, UUID id) {
        return revisar(campanaId, id, apoyo -> apoyo.descartar(reloj.instant()));
    }

    @Transactional(readOnly = true)
    public List<ApoyoConsultado> listar(UUID campanaId, FiltroApoyos filtro) {
        campanas.exigirQueExista(campanaId);
        return apoyos.listar(campanaId, filtro);
    }

    @Transactional(readOnly = true)
    public List<ResumenLider> resumirPorLider(UUID campanaId) {
        campanas.exigirQueExista(campanaId);
        return apoyos.resumirPorLider(campanaId);
    }

    private Apoyo revisar(UUID campanaId, UUID id, UnaryOperator<Apoyo> decision) {
        campanas.exigirActiva(campanaId);
        Apoyo apoyo = apoyos.buscar(campanaId, id)
                .orElseThrow(() -> ReglaIncumplida.noEncontrado("No existe ese apoyo en esta campaña."));
        Apoyo revisado = decision.apply(apoyo);
        apoyos.guardarRevision(revisado);
        return revisado;
    }
}
