package co.plataformaelectoral.aplicacion;

import java.time.Clock;
import java.time.LocalDate;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.function.Function;
import java.util.function.UnaryOperator;
import java.util.stream.Collectors;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import co.plataformaelectoral.aplicacion.puertos.Apoyos;
import co.plataformaelectoral.aplicacion.puertos.Consultas;
import co.plataformaelectoral.aplicacion.puertos.Documentos;
import co.plataformaelectoral.dominio.Apoyo;
import co.plataformaelectoral.dominio.DatosApoyo;
import co.plataformaelectoral.dominio.Lider;
import co.plataformaelectoral.dominio.Origen;
import co.plataformaelectoral.dominio.Procedencia;
import co.plataformaelectoral.dominio.ReglaIncumplida;

@Service
@Transactional
public class GestionApoyos {

    private static final Totales SIN_REGISTROS = new Totales(0, 0, 0, 0, 0, 0, 0, 0, 0, 0);

    private final GestionCampanas campanas;
    private final GestionLideres lideres;
    private final GestionGrupos grupos;
    private final Apoyos apoyos;
    private final Documentos documentos;
    private final Consultas consultas;
    private final Clock reloj;

    public GestionApoyos(GestionCampanas campanas, GestionLideres lideres, GestionGrupos grupos, Apoyos apoyos,
            Documentos documentos, Consultas consultas, Clock reloj) {
        this.campanas = campanas;
        this.lideres = lideres;
        this.grupos = grupos;
        this.apoyos = apoyos;
        this.documentos = documentos;
        this.consultas = consultas;
        this.reloj = reloj;
    }

    public ApoyoConsultado registrar(UUID campanaId, UUID liderId, DatosApoyo datos, Origen origen, Procedencia procedencia) {
        campanas.exigirActiva(campanaId);
        Lider lider = lideres.buscar(campanaId, liderId);
        Apoyo apoyo = Apoyo.nuevo(lider, datos, origen, procedencia, reloj.instant());
        apoyos.guardar(apoyo);
        return apoyos.consultar(campanaId, apoyo.id());
    }

    /** El día de hoy en Colombia. */
    public LocalDate hoy() {
        return LocalDate.ofInstant(reloj.instant(), Procedencia.COLOMBIA);
    }

    public ApoyoConsultado confirmar(UUID campanaId, UUID id, DatosApoyo correctos) {
        return revisar(campanaId, id, apoyo -> apoyo.confirmar(correctos, reloj.instant()));
    }

    public ApoyoConsultado corregir(UUID campanaId, UUID id, DatosApoyo correctos) {
        ApoyoConsultado corregido = revisar(campanaId, id, apoyo -> apoyo.corregir(correctos, reloj.instant()));
        consultas.borrarSinApoyo(campanaId);
        return corregido;
    }

    public ApoyoConsultado descartar(UUID campanaId, UUID id, String motivo) {
        return revisar(campanaId, id, apoyo -> apoyo.descartar(motivo, reloj.instant()));
    }

    public ApoyoConsultado marcarMalEscrita(UUID campanaId, UUID id, String comoEstaEscrita) {
        return revisar(campanaId, id, apoyo -> apoyo.marcarMalEscrita(comoEstaEscrita, reloj.instant()));
    }

    @Transactional(readOnly = true)
    public List<ApoyoConsultado> listar(UUID campanaId, FiltroApoyos filtro) {
        campanas.exigirQueExista(campanaId);
        exigirQueExistan(campanaId, filtro.liderId(), filtro.grupoId());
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

    @Transactional(readOnly = true)
    public List<ResumenGrupo> resumirPorGrupo(UUID campanaId) {
        List<Lider> todos = lideres.listar(campanaId);
        Map<UUID, Totales> conSublideres = sumarHaciaArriba(todos, apoyos.totalesPorLider(campanaId));
        Map<UUID, Lider> porId = porId(todos);
        return grupos.listar(campanaId).stream().map(grupo -> {
            List<Lider> encabezados = todos.stream().filter(lider -> grupo.id().equals(lider.grupoId())).toList();
            long sublideres = todos.stream()
                    .filter(Lider::esSublider)
                    .filter(lider -> grupo.id().equals(cabeza(lider, porId).grupoId()))
                    .count();
            Totales totales = encabezados.stream()
                    .map(lider -> conSublideres.get(lider.id()))
                    .reduce(SIN_REGISTROS, Totales::mas);
            return new ResumenGrupo(grupo.id(), grupo.nombre(), encabezados.size(), sublideres, totales);
        }).toList();
    }

    /**
     * Por qué no cuenta todo lo que se entregó. Los filtros son los mismos del listado de apoyos.
     *
     * @param liderId       {@code null} para no filtrar por líder
     * @param conSublideres si además del líder se quieren todos los que tiene por debajo
     * @param grupoId       {@code null} para no filtrar por grupo
     */
    @Transactional(readOnly = true)
    public Explicacion explicar(UUID campanaId, UUID liderId, boolean conSublideres, UUID grupoId) {
        exigirQueExistan(campanaId, liderId, grupoId);
        List<Lider> todos = lideres.listar(campanaId);
        Map<UUID, Lider> porId = porId(todos);
        Set<UUID> quienes = todos.stream()
                .filter(lider -> liderId == null || lider.id().equals(liderId)
                        || conSublideres && estaBajo(lider, liderId, porId))
                .filter(lider -> grupoId == null || grupoId.equals(cabeza(lider, porId).grupoId()))
                .map(Lider::id)
                .collect(Collectors.toSet());
        if (quienes.isEmpty()) {
            return Explicacion.de(SIN_REGISTROS, List.of(), Map.of(), Map.of(), Map.of(), List.of());
        }
        Map<UUID, Totales> porLider = apoyos.totalesPorLider(campanaId);
        Totales totales = quienes.stream()
                .map(id -> porLider.getOrDefault(id, SIN_REGISTROS)).reduce(SIN_REGISTROS, Totales::mas);
        return Explicacion.de(
                totales,
                totales.duplicados() == 0 ? List.of() : apoyos.hojasRepetidas(campanaId, quienes),
                totales.repetidosDespues() == 0 ? Map.of() : apoyos.aQuienLeCuentanLosRepetidos(campanaId, quienes),
                totales.descartados() == 0 ? Map.of() : apoyos.motivosDeDescarte(campanaId, quienes),
                totales.fueraDelTerritorio() == 0 ? Map.of() : apoyos.dondeVotanLosDeAfuera(campanaId, quienes),
                documentos.repetidos(campanaId, quienes));
    }

    private void exigirQueExistan(UUID campanaId, UUID liderId, UUID grupoId) {
        if (liderId != null) {
            lideres.buscar(campanaId, liderId);
        }
        if (grupoId != null) {
            grupos.buscar(campanaId, grupoId);
        }
    }

    /** Si es ese líder o trabaja para él, directamente o a través de otros. */
    private static boolean estaBajo(Lider lider, UUID deQuien, Map<UUID, Lider> porId) {
        for (Lider actual = lider; actual != null; actual = porId.get(actual.liderPadreId())) {
            if (actual.id().equals(deQuien)) {
                return true;
            }
        }
        return false;
    }

    private static Lider cabeza(Lider lider, Map<UUID, Lider> porId) {
        Lider actual = lider;
        while (actual.esSublider()) {
            actual = porId.get(actual.liderPadreId());
        }
        return actual;
    }

    private static Map<UUID, Lider> porId(List<Lider> todos) {
        return todos.stream().collect(Collectors.toMap(Lider::id, Function.identity()));
    }

    /** Le suma lo de cada líder a él mismo y a todos los que tiene por encima, hasta llegar a la cabeza. */
    private static Map<UUID, Totales> sumarHaciaArriba(List<Lider> todos, Map<UUID, Totales> propios) {
        Map<UUID, Lider> porId = porId(todos);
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
        apoyos.guardarRevision(decision.apply(apoyo), apoyo.estado());
        return apoyos.consultar(campanaId, id);
    }
}
