package co.plataformaelectoral.aplicacion;

import java.time.Clock;
import java.time.LocalDate;
import java.util.Collection;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.TreeMap;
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
import co.plataformaelectoral.dominio.UmbralCalidad;
import co.plataformaelectoral.dominio.Usuario;

@Service
@Transactional
public class GestionApoyos {

    private final GestionCampanas campanas;
    private final GestionLideres lideres;
    private final GestionGrupos grupos;
    private final Apoyos apoyos;
    private final Documentos documentos;
    private final Consultas consultas;
    private final UmbralCalidad umbral;
    private final Clock reloj;

    public GestionApoyos(GestionCampanas campanas, GestionLideres lideres, GestionGrupos grupos, Apoyos apoyos,
            Documentos documentos, Consultas consultas, UmbralCalidad umbral, Clock reloj) {
        this.campanas = campanas;
        this.lideres = lideres;
        this.grupos = grupos;
        this.apoyos = apoyos;
        this.documentos = documentos;
        this.consultas = consultas;
        this.umbral = umbral;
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

    public ApoyoConsultado confirmar(UUID campanaId, UUID id, DatosApoyo correctos, Usuario quien) {
        return revisarElPapel(campanaId, id, apoyo -> apoyo.confirmar(correctos, reloj.instant()), quien);
    }

    public ApoyoConsultado corregir(UUID campanaId, UUID id, DatosApoyo correctos, Usuario quien) {
        return revisarElPapel(campanaId, id, apoyo -> apoyo.corregir(correctos, reloj.instant()), quien);
    }

    /** Vale solo en esta campaña: el motivo puede ser de este candidato, y un descarte no se puede deshacer. */
    public ApoyoConsultado descartar(UUID campanaId, UUID id, String motivo) {
        revisar(campanaId, id, apoyo -> apoyo.descartar(motivo, reloj.instant()));
        return apoyos.consultar(campanaId, id);
    }

    public ApoyoConsultado marcarMalEscrita(UUID campanaId, UUID id, String comoEstaEscrita, Usuario quien) {
        return revisarElPapel(campanaId, id, apoyo -> apoyo.marcarMalEscrita(comoEstaEscrita, reloj.instant()), quien);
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
                        propios.getOrDefault(lider.id(), Totales.NADA), conSublideres.get(lider.id())))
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
                    .reduce(Totales.NADA, Totales::mas);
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
        Set<UUID> quienes = quienes(campanaId, liderId, conSublideres, grupoId);
        return motivos(campanaId, quienes).explicar(quienes);
    }

    /** Lo que hace falta para explicarlos juntos o uno por uno, sin volver a contar por cada líder. */
    Motivos motivos(UUID campanaId, Set<UUID> quienes) {
        if (quienes.isEmpty()) {
            return new Motivos(Map.of(), List.of(), Map.of(), Map.of(), Map.of(), List.of());
        }
        Map<UUID, Totales> porLider = apoyos.totalesPorLider(campanaId);
        Totales totales = quienes.stream()
                .map(id -> porLider.getOrDefault(id, Totales.NADA)).reduce(Totales.NADA, Totales::mas);
        return new Motivos(
                porLider,
                totales.duplicados() == 0 ? List.of() : apoyos.hojasRepetidas(campanaId, quienes),
                totales.repetidosDespues() == 0 ? Map.of() : apoyos.aQuienLeCuentanLosRepetidos(campanaId, quienes),
                totales.descartados() == 0 ? Map.of() : apoyos.motivosDeDescarte(campanaId, quienes),
                totales.fueraDelTerritorio() == 0 ? Map.of() : apoyos.dondeVotanLosDeAfuera(campanaId, quienes),
                documentos.repetidos(campanaId, quienes));
    }

    /** Qué tan correcto es lo que se entregó, y dónde vota esa gente. Los filtros son los mismos de {@link #explicar}. */
    @Transactional(readOnly = true)
    public Medicion medir(UUID campanaId, UUID liderId, boolean conSublideres, UUID grupoId) {
        Set<UUID> quienes = quienes(campanaId, liderId, conSublideres, grupoId);
        if (quienes.isEmpty()) {
            return new Medicion(Calidad.NADA, List.of(), List.of());
        }
        Map<LocalDate, Calidad> porDia = new TreeMap<>();
        apoyos.calidadPorLider(campanaId).forEach((lider, entregas) -> {
            if (quienes.contains(lider)) {
                entregas.forEach(e -> porDia.merge(e.entregadoEl(), e.calidad(), Calidad::mas));
            }
        });
        List<CalidadDeEntrega> entregas = porDia.entrySet().stream()
                .map(e -> new CalidadDeEntrega(e.getKey(), e.getValue())).toList();
        return new Medicion(sumar(entregas), entregas, apoyos.dondeVotan(campanaId, quienes));
    }

    /** La de lo que entregó cada uno directamente. Quien no ha entregado nada que se pueda medir no aparece. */
    Map<UUID, Calidad> calidades(UUID campanaId) {
        return apoyos.calidadPorLider(campanaId).entrySet().stream()
                .collect(Collectors.toMap(Map.Entry::getKey, entregas -> sumar(entregas.getValue())));
    }

    /** Los que tienen muchas fallas en lo que entregaron ellos mismos, el de menor calidad primero. */
    @Transactional(readOnly = true)
    public List<PorReevaluar> porReevaluar(UUID campanaId) {
        Map<UUID, Lider> porId = porId(lideres.listar(campanaId));
        return apoyos.calidadPorLider(campanaId).entrySet().stream()
                .filter(e -> sumar(e.getValue()).porReevaluar(umbral))
                .map(e -> PorReevaluar.de(porId.get(e.getKey()), sumar(e.getValue()), e.getValue(), umbral))
                .sorted(Comparator.comparingDouble(PorReevaluar::calidad).thenComparing(PorReevaluar::nombre))
                .toList();
    }

    private static Calidad sumar(Collection<CalidadDeEntrega> entregas) {
        return entregas.stream().map(CalidadDeEntrega::calidad).reduce(Calidad.NADA, Calidad::mas);
    }

    Set<UUID> quienes(UUID campanaId, UUID liderId, boolean conSublideres, UUID grupoId) {
        exigirQueExistan(campanaId, liderId, grupoId);
        List<Lider> todos = lideres.listar(campanaId);
        Map<UUID, Lider> porId = porId(todos);
        return todos.stream()
                .filter(lider -> liderId == null || lider.id().equals(liderId)
                        || conSublideres && estaBajo(lider, liderId, porId))
                .filter(lider -> grupoId == null || grupoId.equals(cabeza(lider, porId).grupoId()))
                .map(Lider::id)
                .collect(Collectors.toSet());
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
            Totales propio = propios.getOrDefault(lider.id(), Totales.NADA);
            for (Lider actual = lider; actual != null; actual = porId.get(actual.liderPadreId())) {
                sumas.merge(actual.id(), propio, Totales::mas);
            }
        }
        return sumas;
    }

    /**
     * Lo que dice la hoja no depende del candidato: si el listado también se asignó a otra campaña, allá queda igual. Solo
     * donde esta persona también trabaja, y si allá nadie lo había cambiado.
     */
    private ApoyoConsultado revisarElPapel(UUID campanaId, UUID id, UnaryOperator<Apoyo> decision, Usuario quien) {
        Apoyo antes = revisar(campanaId, id, decision);
        consultas.borrarSinApoyo(campanaId);
        for (Apoyo otro : apoyos.delMismoRenglon(antes)) {
            if (quien.alcanza(otro.campanaId()) && campanas.estaActiva(otro.campanaId()) && otro.diceLoMismoQue(antes)) {
                apoyos.guardarRevision(decision.apply(otro), otro.estado());
                consultas.borrarSinApoyo(otro.campanaId());
            }
        }
        return apoyos.consultar(campanaId, id);
    }

    /** Devuelve cómo estaba. */
    private Apoyo revisar(UUID campanaId, UUID id, UnaryOperator<Apoyo> decision) {
        campanas.exigirActiva(campanaId);
        Apoyo apoyo = apoyos.buscar(campanaId, id)
                .orElseThrow(() -> ReglaIncumplida.noEncontrado("No existe ese apoyo en esta campaña."));
        apoyos.guardarRevision(decision.apply(apoyo), apoyo.estado());
        return apoyo;
    }
}
