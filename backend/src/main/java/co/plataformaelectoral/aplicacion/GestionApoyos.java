package co.plataformaelectoral.aplicacion;

import java.time.Clock;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.function.Function;
import java.util.function.UnaryOperator;
import java.util.stream.Collectors;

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
        if (filtro.liderId() != null) {
            lideres.buscar(campanaId, filtro.liderId());
        }
        return apoyos.listar(campanaId, filtro);
    }

    @Transactional(readOnly = true)
    public List<ResumenLider> resumirPorLider(UUID campanaId) {
        List<Lider> todos = lideres.listar(campanaId);
        Map<UUID, Totales> propios = apoyos.totalesPorLider(campanaId);
        Map<UUID, Totales> conSublideres = sumarHaciaArriba(todos, propios);
        return todos.stream()
                .map(lider -> new ResumenLider(
                        lider.id(), lider.nombre(), lider.liderPadreId(),
                        propios.getOrDefault(lider.id(), SIN_REGISTROS), conSublideres.get(lider.id())))
                .toList();
    }

    /** Le suma lo de cada líder a él mismo y a todos los que tiene por encima, hasta llegar a la cabeza. */
    private static Map<UUID, Totales> sumarHaciaArriba(List<Lider> todos, Map<UUID, Totales> propios) {
        Map<UUID, Lider> porId = todos.stream().collect(Collectors.toMap(Lider::id, Function.identity()));
        Map<UUID, Totales> sumas = new HashMap<>();
        for (Lider lider : todos) {
            Totales propio = propios.getOrDefault(lider.id(), SIN_REGISTROS);
            for (Lider actual = lider; actual != null; actual = porId.get(actual.liderPadreId())) {
                sumas.merge(actual.id(), propio, Totales::mas);
            }
        }
        return sumas;
    }

    private ApoyoConsultado revisar(UUID campanaId, UUID id, UnaryOperator<Apoyo> decision) {
        campanas.exigirActiva(campanaId);
        Apoyo apoyo = apoyos.buscar(campanaId, id)
                .orElseThrow(() -> ReglaIncumplida.noEncontrado("No existe ese apoyo en esta campaña."));
        apoyos.guardarRevision(decision.apply(apoyo));
        return apoyos.consultar(campanaId, id);
    }
}
