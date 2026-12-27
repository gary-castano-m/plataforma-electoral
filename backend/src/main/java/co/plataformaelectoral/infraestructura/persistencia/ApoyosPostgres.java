package co.plataformaelectoral.infraestructura.persistencia;

import java.sql.ResultSet;
import java.sql.SQLException;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;

import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Repository;

import co.plataformaelectoral.aplicacion.ApoyoConsultado;
import co.plataformaelectoral.aplicacion.FiltroApoyos;
import co.plataformaelectoral.aplicacion.Situacion;
import co.plataformaelectoral.aplicacion.Totales;
import co.plataformaelectoral.aplicacion.puertos.Apoyos;
import co.plataformaelectoral.dominio.Apoyo;
import co.plataformaelectoral.dominio.Cedula;
import co.plataformaelectoral.dominio.EstadoApoyo;
import co.plataformaelectoral.dominio.Origen;
import co.plataformaelectoral.dominio.ReglaIncumplida;

@Repository
class ApoyosPostgres implements Apoyos {

    /**
     * Compara unos apoyos con los demás de su campaña. Va entre {@code COMPARAR} y {@code COMPARADOS} la consulta
     * que los escoge: primero se escoge la página y después se compara, para no comparar los que no se van a mostrar.
     *
     * <p>Solo se comparan los confirmados: la cédula de uno por revisar puede estar mal leída, y sería acusar de
     * repetido a quien no lo es. Las situaciones son los nombres de {@link Situacion}.
     */
    private static final String COMPARAR = """
            select a.*, dueno.nombre as entregado_por,
                   case
                       when a.estado <> 'CONFIRMADO' then a.estado
                       when propia.primera is not null then 'DUPLICADO_PROPIO'
                       when otros.nombres is null then 'SIN_VALIDAR'
                       when otros.alguno_antes then 'REPETIDO_DESPUES'
                       else 'REPETIDO_PRIMERO'
                   end as situacion,
                   propia.primera as ya_entregado_en,
                   coalesce(otros.nombres, '{}') as otros_lideres
            from (
            """;

    private static final String COMPARADOS = """
            ) a
            join lider dueno on dueno.id = a.lider_id
            left join lateral (
                select min(anterior.creado_en) as primera
                from apoyo anterior
                where a.estado = 'CONFIRMADO'
                  and anterior.campana_id = a.campana_id and anterior.cedula = a.cedula
                  and anterior.estado = 'CONFIRMADO' and anterior.lider_id = a.lider_id
                  and (anterior.creado_en, anterior.id) < (a.creado_en, a.id)
            ) propia on true
            left join lateral (
                select array_agg(cada_lider.nombre order by cada_lider.primera, cada_lider.id) as nombres,
                       bool_or(cada_lider.antes) as alguno_antes
                from (
                    select l.id, l.nombre, min(otro.creado_en) as primera,
                           bool_or((otro.creado_en, otro.id) < (a.creado_en, a.id)) as antes
                    from apoyo otro
                    join lider l on l.id = otro.lider_id
                    where a.estado = 'CONFIRMADO'
                      and otro.campana_id = a.campana_id and otro.cedula = a.cedula
                      and otro.estado = 'CONFIRMADO' and otro.lider_id <> a.lider_id
                    group by l.id, l.nombre
                ) cada_lider
            ) otros on true
            order by a.creado_en, a.id
            """;

    private final JdbcClient jdbc;

    ApoyosPostgres(JdbcClient jdbc) {
        this.jdbc = jdbc;
    }

    @Override
    public void guardar(Apoyo apoyo) {
        jdbc.sql("""
                insert into apoyo (id, campana_id, lider_id, cedula, nombre, celular, puesto_reportado,
                                   cedula_leida, nombre_leido, origen, estado, creado_en, revisado_en)
                values (:id, :campanaId, :liderId, :cedula, :nombre, :celular, :puestoReportado,
                        :cedulaLeida, :nombreLeido, :origen, :estado, :creadoEn, :revisadoEn)
                """)
                .param("id", apoyo.id())
                .param("campanaId", apoyo.campanaId())
                .param("liderId", apoyo.liderId())
                .param("cedula", numero(apoyo))
                .param("nombre", apoyo.nombre())
                .param("celular", apoyo.celular())
                .param("puestoReportado", apoyo.puestoReportado())
                .param("cedulaLeida", apoyo.cedulaLeida())
                .param("nombreLeido", apoyo.nombreLeido())
                .param("origen", apoyo.origen().name())
                .param("estado", apoyo.estado().name())
                .param("creadoEn", Fechas.aBaseDeDatos(apoyo.creadoEn()))
                .param("revisadoEn", Fechas.aBaseDeDatos(apoyo.revisadoEn()))
                .update();
    }

    @Override
    public void guardarRevision(Apoyo apoyo) {
        // Si dos personas revisan el mismo apoyo a la vez, solo la primera encuentra POR_REVISAR.
        int cambiados = jdbc.sql("""
                update apoyo
                set cedula = :cedula, nombre = :nombre, celular = :celular, puesto_reportado = :puestoReportado,
                    estado = :estado, revisado_en = :revisadoEn
                where campana_id = :campanaId and id = :id and estado = 'POR_REVISAR'
                """)
                .param("cedula", numero(apoyo))
                .param("nombre", apoyo.nombre())
                .param("celular", apoyo.celular())
                .param("puestoReportado", apoyo.puestoReportado())
                .param("estado", apoyo.estado().name())
                .param("revisadoEn", Fechas.aBaseDeDatos(apoyo.revisadoEn()))
                .param("campanaId", apoyo.campanaId())
                .param("id", apoyo.id())
                .update();
        if (cambiados == 0) {
            throw ReglaIncumplida.conflicto("Otra persona acaba de revisar este apoyo.");
        }
    }

    @Override
    public Optional<Apoyo> buscar(UUID campanaId, UUID id) {
        return jdbc.sql("select * from apoyo where campana_id = :campanaId and id = :id")
                .param("campanaId", campanaId)
                .param("id", id)
                .query(this::leer)
                .optional();
    }

    @Override
    public ApoyoConsultado consultar(UUID campanaId, UUID id) {
        return jdbc.sql(COMPARAR + "select * from apoyo where campana_id = :campanaId and id = :id" + COMPARADOS)
                .param("campanaId", campanaId)
                .param("id", id)
                .query(this::leerConsultado)
                .single();
    }

    @Override
    public List<ApoyoConsultado> listar(UUID campanaId, FiltroApoyos filtro) {
        String estado = filtro.estado() == null ? null : filtro.estado().name();
        return jdbc.sql(COMPARAR + """
                select * from apoyo
                where campana_id = :campanaId
                  and (cast(:liderId as uuid) is null or lider_id in (
                      with recursive su_gente as (
                          select id from lider where campana_id = :campanaId and id = :liderId
                          union all
                          select hijo.id from lider hijo join su_gente on hijo.lider_padre_id = su_gente.id
                          where hijo.campana_id = :campanaId and :conSublideres
                      )
                      select id from su_gente))
                  and (cast(:grupoId as uuid) is null or lider_id in (
                      with recursive del_grupo as (
                          select id from lider where campana_id = :campanaId and grupo_id = :grupoId
                          union all
                          select hijo.id from lider hijo join del_grupo on hijo.lider_padre_id = del_grupo.id
                          where hijo.campana_id = :campanaId
                      )
                      select id from del_grupo))
                  and (cast(:estado as text) is null or estado = :estado)
                order by creado_en, id
                limit :tamano offset :saltar
                """ + COMPARADOS)
                .param("campanaId", campanaId)
                .param("liderId", filtro.liderId())
                .param("conSublideres", filtro.conSublideres())
                .param("grupoId", filtro.grupoId())
                .param("estado", estado)
                .param("tamano", filtro.tamano())
                .param("saltar", (long) filtro.pagina() * filtro.tamano())
                .query(this::leerConsultado)
                .list();
    }

    @Override
    public Map<UUID, Totales> totalesPorLider(UUID campanaId) {
        Map<UUID, Totales> totales = new HashMap<>();
        // Pone en fila a quienes entregaron cada cédula. "puesto" es el lugar entre todas las entregas, "entrega" el
        // lugar entre las del mismo líder (de la 2 en adelante son duplicados) y "varios", si la trajo más de uno.
        // Así recorre la tabla una sola vez, en lugar de buscar los repetidos de cada apoyo por separado.
        jdbc.sql("""
                with en_fila as (
                    select lider_id, estado,
                           row_number() over (partition by estado, cedula order by creado_en, id) as puesto,
                           row_number() over (partition by estado, cedula, lider_id order by creado_en, id) as entrega,
                           min(lider_id::text) over (partition by estado, cedula)
                               <> max(lider_id::text) over (partition by estado, cedula) as varios
                    from apoyo
                    where campana_id = :campanaId
                )
                select lider_id,
                       count(*) filter (where estado = 'CONFIRMADO' and entrega = 1 and not varios) as sin_validar,
                       count(*) filter (where estado = 'CONFIRMADO' and entrega = 1 and varios and puesto = 1)
                           as repetidos_primero,
                       count(*) filter (where estado = 'CONFIRMADO' and entrega = 1 and varios and puesto > 1)
                           as repetidos_despues,
                       count(*) filter (where estado = 'CONFIRMADO' and entrega > 1) as duplicados,
                       count(*) filter (where estado = 'POR_REVISAR') as por_revisar,
                       count(*) filter (where estado = 'DESCARTADO') as descartados
                from en_fila
                group by lider_id
                """)
                .param("campanaId", campanaId)
                .query(fila -> {
                    totales.put(fila.getObject("lider_id", UUID.class), new Totales(
                            fila.getLong("sin_validar"),
                            fila.getLong("repetidos_primero"),
                            fila.getLong("repetidos_despues"),
                            fila.getLong("duplicados"),
                            fila.getLong("por_revisar"),
                            fila.getLong("descartados")));
                });
        return totales;
    }

    private ApoyoConsultado leerConsultado(ResultSet fila, int numero) throws SQLException {
        return new ApoyoConsultado(
                leer(fila, numero),
                fila.getString("entregado_por"),
                Situacion.valueOf(fila.getString("situacion")),
                Fechas.leer(fila, "ya_entregado_en"),
                List.of((String[]) fila.getArray("otros_lideres").getArray()));
    }

    private static String numero(Apoyo apoyo) {
        return apoyo.cedula() == null ? null : apoyo.cedula().numero();
    }

    private Apoyo leer(ResultSet fila, int numero) throws SQLException {
        String cedula = fila.getString("cedula");
        return new Apoyo(
                fila.getObject("id", UUID.class),
                fila.getObject("campana_id", UUID.class),
                fila.getObject("lider_id", UUID.class),
                cedula == null ? null : new Cedula(cedula),
                fila.getString("nombre"),
                fila.getString("celular"),
                fila.getString("puesto_reportado"),
                fila.getString("cedula_leida"),
                fila.getString("nombre_leido"),
                Origen.valueOf(fila.getString("origen")),
                EstadoApoyo.valueOf(fila.getString("estado")),
                Fechas.leer(fila, "creado_en"),
                Fechas.leer(fila, "revisado_en"));
    }
}
