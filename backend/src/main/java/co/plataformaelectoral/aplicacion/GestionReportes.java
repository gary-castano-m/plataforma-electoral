package co.plataformaelectoral.aplicacion;

import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.UUID;
import java.util.function.Function;
import java.util.stream.Collectors;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Isolation;
import org.springframework.transaction.annotation.Transactional;

import co.plataformaelectoral.aplicacion.puertos.Imprenta;
import co.plataformaelectoral.dominio.Campana;
import co.plataformaelectoral.dominio.CensoDefinitivo;
import co.plataformaelectoral.dominio.Lider;
import co.plataformaelectoral.dominio.Procedencia;

/** Arma los reportes con las mismas cuentas de la pantalla, para que nunca digan números distintos. */
@Service
public class GestionReportes {

    public record Pdf(String nombre, byte[] contenido) {
    }

    /** Primero lo que no cuenta, que es por lo que se pregunta. */
    private static final List<Situacion> EN_ORDEN = List.of(
            Situacion.FUERA_DEL_TERRITORIO, Situacion.FUERA_DEL_CENSO, Situacion.MAL_ESCRITA, Situacion.REPETIDO_DESPUES,
            Situacion.DUPLICADO_PROPIO, Situacion.DESCARTADO, Situacion.POR_REVISAR,
            Situacion.VALIDADO, Situacion.SIN_VALIDAR, Situacion.REPETIDO_PRIMERO);

    private final GestionCampanas campanas;
    private final GestionLideres lideres;
    private final GestionApoyos apoyos;
    private final Imprenta imprenta;
    private final CensoDefinitivo censo;
    private final Clock reloj;

    public GestionReportes(GestionCampanas campanas, GestionLideres lideres, GestionApoyos apoyos, Imprenta imprenta,
            CensoDefinitivo censo, Clock reloj) {
        this.campanas = campanas;
        this.lideres = lideres;
        this.apoyos = apoyos;
        this.imprenta = imprenta;
        this.censo = censo;
        this.reloj = reloj;
    }

    /**
     * Los filtros son los mismos de {@link GestionApoyos#explicar}.
     *
     * <p>Se hacen varias consultas. Con este aislamiento todas ven la base como estaba al empezar: si alguien registra
     * algo mientras tanto, la suma de los líderes sigue dando el total.
     */
    @Transactional(readOnly = true, isolation = Isolation.REPEATABLE_READ)
    public Pdf porLider(UUID campanaId, UUID liderId, boolean conSublideres, UUID grupoId) {
        Reporte reporte = resumir(campanaId, liderId, conSublideres, grupoId);
        return new Pdf(archivo("Reporte", reporte), imprenta.imprimir(reporte));
    }

    /**
     * De la campaña, un grupo o un líder con toda su gente, hasta el último sublíder y cada uno de sus registros.
     *
     * @param liderId {@code null} para no filtrar por líder
     * @param grupoId {@code null} para no filtrar por grupo
     * @param filtro  a quiénes se detalla y a quiénes solo en la tabla
     */
    @Transactional(readOnly = true, isolation = Isolation.REPEATABLE_READ)
    public Pdf detallado(UUID campanaId, UUID liderId, UUID grupoId, FiltroDetalle filtro) {
        Reporte resumen = resumir(campanaId, liderId, true, grupoId);
        Map<UUID, Lider> porId = lideres.listar(campanaId).stream()
                .collect(Collectors.toMap(Lider::id, Function.identity()));
        Map<UUID, String> grupos = apoyos.resumirPorGrupo(campanaId).stream()
                .collect(Collectors.toMap(ResumenGrupo::grupoId, ResumenGrupo::nombre));
        Map<UUID, Calidad> calidades = apoyos.calidades(campanaId);

        List<ReporteDetallado.Persona> personas = resumen.renglones().stream()
                .filter(r -> !r.esGrupo() && r.propio().entregados() > 0)
                .filter(r -> filtro.abre(haciaArriba(porId.get(r.liderId()), porId)))
                .map(r -> new ReporteDetallado.Persona(
                        r.liderId(), r.nivel(), r.nombre(), encima(porId.get(r.liderId()), porId, grupos), r.propio(),
                        r.calidad(), r.conSuGente(),
                        r.conSuGente() == null
                                ? null : calidadDe(apoyos.quienes(campanaId, r.liderId(), true, null), calidades),
                        // Se buscan solo los de quienes se abrieron: con una rama marcada no hay que leer toda la campaña.
                        detallar(deEl(campanaId, r.liderId()), filtro, true)))
                .filter(persona -> !persona.detalle().estaVacio())
                .toList();
        return new Pdf(archivo("Detallado interno", resumen), imprenta.imprimir(new ReporteDetallado(resumen, filtro, personas)));
    }

    private static String archivo(String que, Reporte reporte) {
        return que + " " + reporte.generado().toLocalDate() + " - " + reporte.campana().nombre()
                + (reporte.esDeToda() ? "" : " - " + reporte.alcance()) + ".pdf";
    }

    /** Los que entregó directamente. */
    private List<ApoyoConsultado> deEl(UUID campanaId, UUID liderId) {
        return apoyos.listar(campanaId, new FiltroApoyos(liderId, false, null, null, null, null, 0, Integer.MAX_VALUE));
    }

    private static List<UUID> haciaArriba(Lider lider, Map<UUID, Lider> porId) {
        List<UUID> ids = new ArrayList<>(List.of(lider.id()));
        Lider arriba = lider;
        while (arriba.liderPadreId() != null) {
            arriba = porId.get(arriba.liderPadreId());
            ids.add(arriba.id());
        }
        if (arriba.grupoId() != null) {
            ids.add(arriba.grupoId());
        }
        ids.add(lider.campanaId());
        return ids;
    }

    private static List<String> encima(Lider lider, Map<UUID, Lider> porId, Map<UUID, String> grupos) {
        List<String> nombres = new ArrayList<>();
        Lider arriba = lider;
        while (arriba.liderPadreId() != null) {
            arriba = porId.get(arriba.liderPadreId());
            nombres.addFirst(arriba.nombre());
        }
        if (arriba.grupoId() != null) {
            nombres.addFirst(grupos.get(arriba.grupoId()));
        }
        return nombres;
    }

    private static ReporteDeLider.Detalle detallar(List<ApoyoConsultado> consultados, FiltroDetalle filtro, boolean interno) {
        Map<Situacion, List<ReporteDeLider.Registro>> porSituacion = consultados.stream()
                .filter(c -> filtro.unoPorUno(c.situacion()))
                .collect(Collectors.groupingBy(ApoyoConsultado::situacion,
                        Collectors.mapping(c -> ReporteDeLider.Registro.de(c, interno), Collectors.toList())));

        record Donde(String puesto, String municipio) {
        }
        Map<Donde, Long> porPuesto = consultados.stream()
                .filter(c -> filtro.porPuesto(c.situacion()))
                .collect(Collectors.groupingBy(c -> c.censo() == null
                        ? new Donde(null, null) : new Donde(c.censo().puesto(), c.censo().municipio()), Collectors.counting()));
        return new ReporteDeLider.Detalle(
                EN_ORDEN.stream().filter(porSituacion::containsKey)
                        .map(situacion -> new ReporteDeLider.Seccion(situacion, porSituacion.get(situacion))).toList(),
                porPuesto.entrySet().stream()
                        .map(e -> new ReporteDeLider.Puesto(e.getKey().puesto(), e.getKey().municipio(), e.getValue()))
                        // Los que faltan por consultar van de últimos, aunque sean más.
                        .sorted(Comparator.comparing((ReporteDeLider.Puesto p) -> p.nombre() == null)
                                .thenComparing(Comparator.comparingLong(ReporteDeLider.Puesto::cantidad).reversed())
                                .thenComparing(p -> p.municipio() + p.nombre()))
                        .toList());
    }

    private Reporte resumir(UUID campanaId, UUID liderId, boolean conSublideres, UUID grupoId) {
        Campana campana = campanas.buscar(campanaId);
        Instant ahora = reloj.instant();
        Set<UUID> ids = apoyos.quienes(campanaId, liderId, conSublideres, grupoId);
        Motivos motivos = apoyos.motivos(campanaId, ids);
        Explicacion explicacion = motivos.explicar(ids);
        Map<UUID, Lider> porId = lideres.listar(campanaId).stream()
                .collect(Collectors.toMap(Lider::id, Function.identity()));
        // Llega en orden alfabético, y así se conserva.
        List<ResumenLider> resumen = apoyos.resumirPorLider(campanaId);

        Map<UUID, Calidad> calidades = apoyos.calidades(campanaId);

        Map<UUID, ResumenLider> quienes = new LinkedHashMap<>();
        List<Reporte.Renglon> renglones = new ArrayList<>();
        String alcance;
        if (liderId != null) {
            ResumenLider lider = resumen.stream().filter(r -> r.liderId().equals(liderId)).findFirst().orElseThrow();
            boolean conGente = conSublideres && resumen.stream().anyMatch(r -> liderId.equals(r.liderPadreId()));
            alcance = lider.nombre() + (conGente ? " y su gente" : "");
            if (conGente) {
                agregar(lider, 0, resumen, calidades, renglones, quienes);
            } else {
                renglones.add(new Reporte.Renglon(
                        liderId, 0, lider.nombre(), lider.propio(), calidadDe(Set.of(liderId), calidades), null));
                quienes.put(liderId, lider);
            }
        } else {
            List<ResumenGrupo> grupos = apoyos.resumirPorGrupo(campanaId).stream()
                    .filter(g -> grupoId == null || g.grupoId().equals(grupoId)).toList();
            alcance = grupoId == null ? "Toda la campaña" : "Grupo " + grupos.getFirst().nombre();
            for (ResumenGrupo grupo : grupos) {
                renglones.add(new Reporte.Renglon(null, 0, grupo.nombre(), null,
                        calidadDe(apoyos.quienes(campanaId, null, false, grupo.grupoId()), calidades), grupo.totales()));
                cabezas(resumen, porId, grupo.grupoId()).forEach(l -> agregar(l, 1, resumen, calidades, renglones, quienes));
            }
            if (grupoId == null) {
                cabezas(resumen, porId, null).forEach(l -> agregar(l, 0, resumen, calidades, renglones, quienes));
            }
        }

        List<Reporte.Detalle> detalles = quienes.values().stream()
                .map(l -> new Reporte.Detalle(
                        l.liderPadreId() == null
                                ? l.nombre() : l.nombre() + ", sublíder de " + porId.get(l.liderPadreId()).nombre(),
                        motivos.explicar(Set.of(l.liderId()))))
                .filter(d -> !d.explicacion().restas().isEmpty() || !d.explicacion().archivosRepetidos().isEmpty())
                .toList();
        Totales totales = quienes.values().stream().map(ResumenLider::propio).reduce(Totales.NADA, Totales::mas);
        LocalDateTime generado = LocalDateTime.ofInstant(ahora, Procedencia.COLOMBIA);

        return new Reporte(
                campana, alcance, liderId == null && grupoId == null, generado, provisionalHasta(totales, ahora), totales,
                calidadDe(ids, calidades), explicacion, renglones, detalles);
    }

    /** Solo lo que entregó directamente: cada sublíder tiene el suyo. */
    @Transactional(readOnly = true, isolation = Isolation.REPEATABLE_READ)
    public Pdf deLider(UUID campanaId, UUID liderId) {
        Campana campana = campanas.buscar(campanaId);
        Lider lider = lideres.buscar(campanaId, liderId);
        Instant ahora = reloj.instant();
        ReporteDeLider.Detalle detalle = detallar(deEl(campanaId, liderId), FiltroDetalle.NINGUNO, false);

        Motivos motivos = apoyos.motivos(campanaId, Set.of(liderId));
        Totales totales = motivos.totales().getOrDefault(liderId, Totales.NADA);
        LocalDateTime generado = LocalDateTime.ofInstant(ahora, Procedencia.COLOMBIA);
        byte[] contenido = imprenta.imprimir(new ReporteDeLider(
                campana, lider.nombre(), generado, provisionalHasta(totales, ahora), totales,
                calidadDe(Set.of(liderId), apoyos.calidades(campanaId)),
                motivos.explicar(Set.of(liderId)).sinNombrarAOtrosLideres(), detalle));
        return new Pdf("Detalle " + generado.toLocalDate() + " - " + campana.nombre() + " - " + lider.nombre() + ".pdf",
                contenido);
    }

    private static Calidad calidadDe(Set<UUID> quienes, Map<UUID, Calidad> calidades) {
        return quienes.stream().map(id -> calidades.getOrDefault(id, Calidad.NADA)).reduce(Calidad.NADA, Calidad::mas);
    }

    private LocalDate provisionalHasta(Totales t, Instant ahora) {
        boolean hayConsultados = t.validados() + t.fueraDelCenso() + t.fueraDelTerritorio() > 0;
        return hayConsultados && !censo.rigeEn(ahora) ? censo.desde() : null;
    }

    private static List<ResumenLider> cabezas(List<ResumenLider> resumen, Map<UUID, Lider> porId, UUID grupoId) {
        return resumen.stream()
                .filter(r -> r.liderPadreId() == null)
                .filter(r -> Objects.equals(porId.get(r.liderId()).grupoId(), grupoId))
                .toList();
    }

    /** Primero él y después, un nivel más adentro, cada uno de los suyos con los suyos. */
    private static void agregar(
            ResumenLider lider, int nivel, List<ResumenLider> resumen, Map<UUID, Calidad> calidades,
            List<Reporte.Renglon> renglones, Map<UUID, ResumenLider> quienes) {
        List<ResumenLider> suyos = resumen.stream().filter(r -> lider.liderId().equals(r.liderPadreId())).toList();
        renglones.add(new Reporte.Renglon(
                lider.liderId(), nivel, lider.nombre(), lider.propio(), calidadDe(Set.of(lider.liderId()), calidades),
                suyos.isEmpty() ? null : lider.conSublideres()));
        quienes.put(lider.liderId(), lider);
        suyos.forEach(suyo -> agregar(suyo, nivel + 1, resumen, calidades, renglones, quienes));
    }
}
