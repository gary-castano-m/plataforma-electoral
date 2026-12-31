package co.plataformaelectoral.infraestructura.persistencia;

import java.sql.ResultSet;
import java.sql.SQLException;
import java.time.Instant;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;

import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Repository;

import co.plataformaelectoral.aplicacion.ApoyoConsultado;
import co.plataformaelectoral.aplicacion.Calidad;
import co.plataformaelectoral.aplicacion.CalidadDeEntrega;
import co.plataformaelectoral.aplicacion.FiltroApoyos;
import co.plataformaelectoral.aplicacion.HojaRepetida;
import co.plataformaelectoral.aplicacion.Situacion;
import co.plataformaelectoral.aplicacion.Totales;
import co.plataformaelectoral.aplicacion.VotosEnPuesto;
import co.plataformaelectoral.aplicacion.Zona;
import co.plataformaelectoral.aplicacion.puertos.Apoyos;
import co.plataformaelectoral.dominio.Apoyo;
import co.plataformaelectoral.dominio.Cedula;
import co.plataformaelectoral.dominio.CensoDefinitivo;
import co.plataformaelectoral.dominio.ConsultaCenso;
import co.plataformaelectoral.dominio.EstadoApoyo;
import co.plataformaelectoral.dominio.Origen;
import co.plataformaelectoral.dominio.Procedencia;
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
                       when propia.entregado_el is not null then 'DUPLICADO_PROPIO'
                       when censo.veredicto like 'FUERA%' then censo.veredicto
                       when otros.nombres is null and censo.veredicto = 'SIRVE' then 'VALIDADO'
                       when otros.nombres is null then 'SIN_VALIDAR'
                       when otros.alguno_antes then 'REPETIDO_DESPUES'
                       else 'REPETIDO_PRIMERO'
                   end as situacion,
                   propia.entregado_el as ya_entregado_el, propia.archivo as ya_archivo,
                   propia.hoja as ya_hoja, propia.renglon as ya_renglon,
                   coalesce(otros.nombres, '{}') as otros_lideres,
                   censo.resultado as censo_resultado, censo.departamento as censo_departamento,
                   censo.municipio as censo_municipio, censo.puesto as censo_puesto,
                   censo.direccion as censo_direccion, censo.mesa as censo_mesa, censo.novedad as censo_novedad,
                   censo.consultado_por as censo_consultado_por, censo.consultado_en as censo_consultado_en,
                   coalesce(censo.veredicto = 'FALTA_LOCALIDAD', false) as falta_localidad, censo.localidad_sugerida,
                   campana.cargo, campana.departamento, campana.municipio, campana.localidad
            from (
            """;

    private static final String COMPARADOS = """
            ) a
            join lider dueno on dueno.id = a.lider_id
            join campana on campana.id = a.campana_id
            left join consulta_en_territorio censo
                on a.estado = 'CONFIRMADO' and censo.campana_id = a.campana_id and censo.cedula = a.cedula
            left join lateral (
                select anterior.entregado_el, anterior.archivo, anterior.hoja, anterior.renglon
                from apoyo anterior
                where a.estado = 'CONFIRMADO'
                  and anterior.campana_id = a.campana_id and anterior.cedula = a.cedula
                  and anterior.estado = 'CONFIRMADO' and anterior.lider_id = a.lider_id
                  and (anterior.entregado_el, anterior.creado_en, anterior.id) < (a.entregado_el, a.creado_en, a.id)
                order by anterior.entregado_el, anterior.creado_en, anterior.id
                limit 1
            ) propia on true
            left join lateral (
                select array_agg(cada_lider.nombre order by cada_lider.puesto) as nombres,
                       bool_or(cada_lider.antes) as alguno_antes
                from (
                    select l.nombre, min(row(otro.entregado_el, otro.creado_en, otro.id)) as puesto,
                           bool_or((otro.entregado_el, otro.creado_en, otro.id) < (a.entregado_el, a.creado_en, a.id))
                               as antes
                    from apoyo otro
                    join lider l on l.id = otro.lider_id
                    where a.estado = 'CONFIRMADO'
                      and otro.campana_id = a.campana_id and otro.cedula = a.cedula
                      and otro.estado = 'CONFIRMADO' and otro.lider_id <> a.lider_id
                    group by l.id, l.nombre
                ) cada_lider
            ) otros on true
            order by a.entregado_el, a.creado_en, a.id
            """;

    /**
     * La situación de todos los apoyos de una campaña a la vez. Pone en fila a quienes entregaron cada cédula:
     * "puesto" es el lugar entre todas las entregas, "entrega" el lugar entre las del mismo líder (de la 2 en
     * adelante son duplicados) y "varios", si la trajo más de uno. Recorre la tabla una sola vez.
     */
    private static final String CLASIFICADOS = """
            with en_fila as (
                select id, lider_id, estado, cedula, entregado_el,
                       row_number() over por_cedula as puesto,
                       first_value(lider_id) over por_cedula as primer_lider,
                       row_number() over (partition by estado, cedula, lider_id order by entregado_el, creado_en, id)
                           as entrega,
                       min(lider_id::text) over (partition by estado, cedula)
                           <> max(lider_id::text) over (partition by estado, cedula) as varios
                from apoyo
                where campana_id = :campanaId
                window por_cedula as (partition by estado, cedula order by entregado_el, creado_en, id)
            ), clasificados as (
                select en_fila.*, censo.municipio || ' (' || censo.departamento || ')' as donde_vota,
                       censo.veredicto, censo.departamento, censo.municipio, censo.puesto as puesto_oficial,
                       case
                           when estado <> 'CONFIRMADO' then estado
                           when entrega > 1 then 'DUPLICADO_PROPIO'
                           when censo.veredicto like 'FUERA%' then censo.veredicto
                           when not varios and censo.veredicto = 'SIRVE' then 'VALIDADO'
                           when not varios then 'SIN_VALIDAR'
                           when en_fila.puesto = 1 then 'REPETIDO_PRIMERO'
                           else 'REPETIDO_DESPUES'
                       end as situacion
                from en_fila
                left join consulta_en_territorio censo
                    on estado = 'CONFIRMADO' and censo.campana_id = :campanaId and censo.cedula = en_fila.cedula
            )
            """;

    /**
     * Los puestos donde vota la gente de la campaña, cada uno con su localidad: la que confirmó una persona o, si nadie lo
     * ha hecho, la de la lista de la Registraduría. Primero se juntan los puestos y después se busca cada localidad.
     * "LOC. 1 HISTORICA" e "Histórica" son la misma y salen con un solo nombre.
     */
    private static final String PUESTOS = """
            puestos_oficiales as materialized (
                select u.departamento, u.municipio, u.puesto, u.segun_la_lista,
                       first_value(u.localidad) over (
                           partition by u.departamento, u.municipio, clave_lugar(u.localidad)
                           order by u.segun_la_lista, u.localidad) as localidad
                from (
                    select p.*, coalesce(dicha.localidad, lista.localidad) as localidad,
                           dicha.localidad is null and lista.localidad is not null as segun_la_lista
                    from (
                        select distinct departamento, municipio, puesto from consulta_censo
                        where campana_id = :campanaId and resultado = 'EN_CENSO'
                    ) p
                    left join localidad_del_puesto dicha
                        on dicha.campana_id = :campanaId and dicha.municipio = p.municipio and dicha.puesto = p.puesto
                    left join lateral (
                        -- La lista es de Bolivar: en otro departamento puede haber un municipio con el mismo nombre.
                        select localidad_segun_la_lista(p.municipio, p.puesto) as localidad
                        where dicha.localidad is null and clave_lugar(p.departamento) = 'bolivar'
                    ) lista on true
                ) u
            )
            """;

    /** Una hoja es la misma si al menos 3 personas, y el 80 % de las que trae, ya estaban juntas (decisión 0009). */
    private static final int MINIMO_IGUALES = 3;
    private static final double PARTE_IGUAL = 0.8;

    private final JdbcClient jdbc;
    private final CensoDefinitivo censoDefinitivo;

    ApoyosPostgres(JdbcClient jdbc, CensoDefinitivo censoDefinitivo) {
        this.jdbc = jdbc;
        this.censoDefinitivo = censoDefinitivo;
    }

    @Override
    public void guardar(Apoyo apoyo) {
        jdbc.sql("""
                insert into apoyo (id, campana_id, renglon_id, lider_id, cedula, nombre, celular, puesto_reportado,
                                   cedula_leida, nombre_leido, origen, entregado_el, archivo, hoja, renglon,
                                   documento_id, motivo_revision, cedula_mal_escrita, estado, motivo_descarte, creado_en, revisado_en)
                values (:id, :campanaId, :renglonId, :liderId, :cedula, :nombre, :celular, :puestoReportado,
                        :cedulaLeida, :nombreLeido, :origen, :entregadoEl, :archivo, :hoja, :renglon,
                        :documentoId, :motivoRevision, :cedulaMalEscrita, :estado, :motivoDescarte, :creadoEn, :revisadoEn)
                """)
                .param("id", apoyo.id())
                .param("campanaId", apoyo.campanaId())
                .param("renglonId", apoyo.renglonId())
                .param("liderId", apoyo.liderId())
                .param("cedula", numero(apoyo))
                .param("nombre", apoyo.nombre())
                .param("celular", apoyo.celular())
                .param("puestoReportado", apoyo.puestoReportado())
                .param("cedulaLeida", apoyo.cedulaLeida())
                .param("nombreLeido", apoyo.nombreLeido())
                .param("origen", apoyo.origen().name())
                .param("entregadoEl", apoyo.procedencia().entregadoEl())
                .param("archivo", apoyo.procedencia().archivo())
                .param("hoja", apoyo.procedencia().hoja())
                .param("renglon", apoyo.procedencia().renglon())
                .param("documentoId", apoyo.documentoId())
                .param("motivoRevision", apoyo.motivoRevision())
                .param("cedulaMalEscrita", apoyo.cedulaMalEscrita())
                .param("estado", apoyo.estado().name())
                .param("motivoDescarte", apoyo.motivoDescarte())
                .param("creadoEn", Fechas.aBaseDeDatos(apoyo.creadoEn()))
                .param("revisadoEn", Fechas.aBaseDeDatos(apoyo.revisadoEn()))
                .update();
    }

    @Override
    public void guardarRevision(Apoyo apoyo, EstadoApoyo antes) {
        // Si dos personas revisan el mismo apoyo a la vez, solo la primera lo encuentra como estaba.
        int cambiados = jdbc.sql("""
                update apoyo
                set cedula = :cedula, nombre = :nombre, celular = :celular, puesto_reportado = :puestoReportado,
                    estado = :estado, motivo_descarte = :motivoDescarte,
                    cedula_mal_escrita = :cedulaMalEscrita, revisado_en = :revisadoEn
                where campana_id = :campanaId and id = :id and estado = :antes
                """)
                .param("cedula", numero(apoyo))
                .param("nombre", apoyo.nombre())
                .param("celular", apoyo.celular())
                .param("puestoReportado", apoyo.puestoReportado())
                .param("estado", apoyo.estado().name())
                .param("revisadoEn", Fechas.aBaseDeDatos(apoyo.revisadoEn()))
                .param("motivoDescarte", apoyo.motivoDescarte())
                .param("cedulaMalEscrita", apoyo.cedulaMalEscrita())
                .param("antes", antes.name())
                .param("campanaId", apoyo.campanaId())
                .param("id", apoyo.id())
                .update();
        if (cambiados == 0) {
            throw ReglaIncumplida.conflicto("Otra persona acaba de revisar este apoyo.");
        }
    }

    @Override
    public void descartarLosDelDocumento(UUID campanaId, UUID documentoId, String motivo, Instant ahora) {
        jdbc.sql("""
                update apoyo set estado = 'DESCARTADO', motivo_descarte = :motivo, revisado_en = :ahora
                where campana_id = :campanaId and documento_id = :documentoId and estado <> 'DESCARTADO'
                """)
                .param("motivo", motivo)
                .param("ahora", Fechas.aBaseDeDatos(ahora))
                .param("campanaId", campanaId)
                .param("documentoId", documentoId)
                .update();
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
    public List<Apoyo> delDocumento(UUID campanaId, UUID documentoId) {
        return jdbc.sql("""
                select * from apoyo where campana_id = :campanaId and documento_id = :documentoId order by creado_en, id
                """)
                .param("campanaId", campanaId)
                .param("documentoId", documentoId)
                .query(this::leer)
                .list();
    }

    @Override
    public List<Apoyo> delMismoRenglon(Apoyo apoyo) {
        return jdbc.sql("select * from apoyo where renglon_id = :renglonId and campana_id <> :campanaId order by id")
                .param("renglonId", apoyo.renglonId())
                .param("campanaId", apoyo.campanaId())
                .query(this::leer)
                .list();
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
    public List<ApoyoConsultado> consultarConfirmados(UUID campanaId, Cedula cedula) {
        return jdbc.sql(COMPARAR + """
                select * from apoyo where campana_id = :campanaId and cedula = :cedula and estado = 'CONFIRMADO'
                """ + COMPARADOS)
                .param("campanaId", campanaId)
                .param("cedula", cedula.numero())
                .query(this::leerConsultado)
                .list();
    }

    @Override
    public List<ApoyoConsultado> listar(UUID campanaId, FiltroApoyos filtro) {
        String estado = filtro.estado() == null ? null : filtro.estado().name();
        // La situación sale de comparar con toda la campaña, así que ese filtro solo se arma cuando se pide.
        String porSituacion = filtro.situacion() == null ? "" : " and id in (" + CLASIFICADOS
                + "select id from clasificados where situacion = :situacion)";
        Zona zona = filtro.zona();
        String porZona = zona == null ? "" : " and estado = 'CONFIRMADO' and cedula in (with " + PUESTOS + """
                select c.cedula from consulta_censo c
                join puestos_oficiales p
                    on p.departamento = c.departamento and p.municipio = c.municipio and p.puesto = c.puesto
                where c.campana_id = :campanaId and c.resultado = 'EN_CENSO'
                  and p.departamento = :departamento
                  and (cast(:municipio as text) is null or p.municipio = :municipio)
                  and (cast(:localidad as text) is null or p.localidad = :localidad)
                  and (not :sinLocalidad or p.localidad is null)
                  and (cast(:puesto as text) is null or p.puesto = :puesto))
                """;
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
                """ + porSituacion + porZona + """
                 order by entregado_el, creado_en, id
                limit :tamano offset :saltar
                """ + COMPARADOS)
                .param("campanaId", campanaId)
                .param("liderId", filtro.liderId())
                .param("conSublideres", filtro.conSublideres())
                .param("grupoId", filtro.grupoId())
                .param("estado", estado)
                .param("situacion", filtro.situacion() == null ? null : filtro.situacion().name())
                .param("departamento", zona == null ? null : zona.departamento())
                .param("municipio", zona == null ? null : zona.municipio())
                .param("localidad", zona == null ? null : zona.localidad())
                .param("sinLocalidad", zona != null && zona.sinLocalidad())
                .param("puesto", zona == null ? null : zona.puesto())
                .param("tamano", filtro.tamano())
                .param("saltar", (long) filtro.pagina() * filtro.tamano())
                .query(this::leerConsultado)
                .list();
    }

    @Override
    public Map<UUID, Totales> totalesPorLider(UUID campanaId) {
        Map<UUID, Totales> totales = new HashMap<>();
        jdbc.sql(CLASIFICADOS + """
                select lider_id,
                       count(*) filter (where situacion = 'VALIDADO') as validados,
                       count(*) filter (where situacion = 'SIN_VALIDAR') as sin_validar,
                       count(*) filter (where situacion = 'REPETIDO_PRIMERO') as repetidos_primero,
                       count(*) filter (where situacion = 'REPETIDO_DESPUES') as repetidos_despues,
                       count(*) filter (where situacion = 'DUPLICADO_PROPIO') as duplicados,
                       count(*) filter (where situacion = 'POR_REVISAR') as por_revisar,
                       count(*) filter (where situacion = 'DESCARTADO') as descartados,
                       count(*) filter (where situacion = 'MAL_ESCRITA') as mal_escritos,
                       count(*) filter (where situacion = 'FUERA_DEL_CENSO') as fuera_del_censo,
                       count(*) filter (where situacion = 'FUERA_DEL_TERRITORIO') as fuera_del_territorio
                from clasificados
                group by lider_id
                """)
                .param("campanaId", campanaId)
                .query(fila -> {
                    totales.put(fila.getObject("lider_id", UUID.class), new Totales(
                            fila.getLong("validados"),
                            fila.getLong("sin_validar"),
                            fila.getLong("repetidos_primero"),
                            fila.getLong("repetidos_despues"),
                            fila.getLong("duplicados"),
                            fila.getLong("por_revisar"),
                            fila.getLong("descartados"),
                            fila.getLong("mal_escritos"),
                            fila.getLong("fuera_del_censo"),
                            fila.getLong("fuera_del_territorio")));
                });
        return totales;
    }

    @Override
    public Map<UUID, List<CalidadDeEntrega>> calidadPorLider(UUID campanaId) {
        Map<UUID, List<CalidadDeEntrega>> porLider = new HashMap<>();
        jdbc.sql(CLASIFICADOS + """
                select lider_id, entregado_el,
                       count(*) filter (where veredicto <> 'FUERA_DEL_CENSO') as en_censo,
                       count(*) filter (where veredicto = 'FUERA_DEL_CENSO') as fuera_del_censo,
                       count(*) filter (where estado = 'MAL_ESCRITA') as mal_escritos,
                       count(*) filter (where estado = 'CONFIRMADO' and veredicto is null) as por_consultar,
                       count(*) filter (where veredicto = 'SIRVE') as en_territorio,
                       count(*) filter (where veredicto = 'FALTA_LOCALIDAD') as sin_localidad,
                       count(*) filter (where estado = 'CONFIRMADO' and varios) as repetidos
                from clasificados
                where estado = 'MAL_ESCRITA' or estado = 'CONFIRMADO' and entrega = 1
                group by lider_id, entregado_el
                order by entregado_el
                """)
                .param("campanaId", campanaId)
                .query(fila -> {
                    porLider.computeIfAbsent(fila.getObject("lider_id", UUID.class), id -> new ArrayList<>())
                            .add(new CalidadDeEntrega(fila.getObject("entregado_el", LocalDate.class), new Calidad(
                                    fila.getLong("en_censo"), fila.getLong("fuera_del_censo"),
                                    fila.getLong("mal_escritos"), fila.getLong("por_consultar"),
                                    fila.getLong("en_territorio"), fila.getLong("sin_localidad"),
                                    fila.getLong("repetidos"))));
                });
        return porLider;
    }

    @Override
    public List<VotosEnPuesto> dondeVotan(UUID campanaId, Set<UUID> lideres) {
        return jdbc.sql(CLASIFICADOS + ", " + PUESTOS + """
                select p.departamento, p.municipio, p.localidad, p.segun_la_lista, p.puesto,
                       count(distinct c.cedula) as personas, count(*) as registros,
                       count(*) filter (where c.situacion in ('VALIDADO', 'SIN_VALIDAR', 'REPETIDO_PRIMERO')) as cuentan
                from clasificados c
                join puestos_oficiales p on p.departamento = c.departamento and p.municipio = c.municipio
                                        and p.puesto = c.puesto_oficial
                where c.estado = 'CONFIRMADO' and c.lider_id in (:lideres)
                group by p.departamento, p.municipio, p.localidad, p.segun_la_lista, p.puesto
                order by personas desc, p.municipio, p.puesto
                """)
                .param("campanaId", campanaId)
                .param("lideres", lideres)
                .query((fila, numero) -> new VotosEnPuesto(
                        fila.getString("departamento"), fila.getString("municipio"), fila.getString("localidad"),
                        fila.getBoolean("segun_la_lista"), fila.getString("puesto"), fila.getLong("personas"),
                        fila.getLong("cuentan"), fila.getLong("registros")))
                .list();
    }

    @Override
    public List<HojaRepetida> hojasRepetidas(UUID campanaId, Set<UUID> lideres) {
        // Empareja cada hoja con las que el mismo líder entregó antes y cuenta cuántas personas tienen en común.
        // No hace falta mirar a los demás líderes: "entrega" es el lugar entre las entregas del mismo.
        return jdbc.sql("""
                with confirmados as (
                    select id, lider_id, cedula, entregado_el, creado_en, documento_id, archivo, hoja,
                           row_number() over (partition by cedula, lider_id order by entregado_el, creado_en, id)
                               as entrega
                    from apoyo
                    where campana_id = :campanaId and estado = 'CONFIRMADO' and lider_id in (:lideres)
                ), renglones as materialized (
                    -- Dos fotos distintas pueden llamarse igual: si hay documento, tambien separa.
                    select *, dense_rank() over (
                        order by lider_id, entregado_el, documento_id, archivo, coalesce(hoja, 0)) as cual
                    from confirmados
                    where archivo is not null
                ), hojas as (
                    select cual, lider_id, entregado_el, archivo, hoja, count(distinct cedula) as personas,
                           count(*) filter (where entrega > 1) as duplicados
                    from renglones
                    group by cual, lider_id, entregado_el, archivo, hoja
                ), parejas as (
                    select nueva.cual, vieja.cual as original, count(distinct nueva.cedula) as iguales,
                           min(row(vieja.entregado_el, vieja.creado_en, vieja.id)) as llegada
                    from renglones nueva
                    join renglones vieja on vieja.lider_id = nueva.lider_id and vieja.cedula = nueva.cedula
                                        and vieja.cual <> nueva.cual and vieja.entrega < nueva.entrega
                    group by nueva.cual, vieja.cual
                ), mejor as (
                    select distinct on (cual) * from parejas order by cual, iguales desc, llegada
                )
                select h.lider_id, l.nombre, h.entregado_el, h.archivo, h.hoja, h.duplicados,
                       o.entregado_el as original_el, o.archivo as original_archivo, o.hoja as original_hoja
                from mejor m
                join hojas h on h.cual = m.cual
                join hojas o on o.cual = m.original
                join lider l on l.id = h.lider_id
                where m.iguales >= greatest(:minimoIguales, :parteIgual * h.personas)
                order by h.entregado_el, l.nombre, h.archivo, h.hoja
                """)
                .param("campanaId", campanaId)
                .param("lideres", lideres)
                .param("minimoIguales", MINIMO_IGUALES)
                .param("parteIgual", PARTE_IGUAL)
                .query((fila, numero) -> new HojaRepetida(
                        fila.getObject("lider_id", UUID.class),
                        fila.getString("nombre"),
                        new Procedencia(fila.getObject("entregado_el", LocalDate.class), fila.getString("archivo"),
                                fila.getObject("hoja", Integer.class), null),
                        new Procedencia(fila.getObject("original_el", LocalDate.class),
                                fila.getString("original_archivo"),
                                fila.getObject("original_hoja", Integer.class), null),
                        fila.getLong("duplicados")))
                .list();
    }

    @Override
    public Map<UUID, Map<String, Long>> aQuienLeCuentanLosRepetidos(UUID campanaId, Set<UUID> lideres) {
        return contar(CLASIFICADOS + """
                select c.lider_id, l.nombre as clave, count(*) as cantidad
                from clasificados c join lider l on l.id = c.primer_lider
                where c.situacion = 'REPETIDO_DESPUES' and c.lider_id in (:lideres)
                group by c.lider_id, l.id, l.nombre
                """, campanaId, lideres);
    }

    @Override
    public Map<UUID, Map<String, Long>> dondeVotanLosDeAfuera(UUID campanaId, Set<UUID> lideres) {
        return contar(CLASIFICADOS + """
                select lider_id, donde_vota as clave, count(*) as cantidad
                from clasificados
                where situacion = 'FUERA_DEL_TERRITORIO' and lider_id in (:lideres)
                group by lider_id, clave
                """, campanaId, lideres);
    }

    @Override
    public Map<UUID, Map<String, Long>> motivosDeDescarte(UUID campanaId, Set<UUID> lideres) {
        return contar("""
                select lider_id, coalesce(motivo_descarte, 'Sin motivo anotado') as clave, count(*) as cantidad
                from apoyo
                where campana_id = :campanaId and estado = 'DESCARTADO' and lider_id in (:lideres)
                group by lider_id, clave
                """, campanaId, lideres);
    }

    private Map<UUID, Map<String, Long>> contar(String sql, UUID campanaId, Set<UUID> lideres) {
        Map<UUID, Map<String, Long>> cantidades = new HashMap<>();
        jdbc.sql(sql).param("campanaId", campanaId).param("lideres", lideres).query(fila -> {
            // Dos líderes pueden llamarse igual: se suman.
            cantidades.computeIfAbsent(fila.getObject("lider_id", UUID.class), id -> new HashMap<>())
                    .merge(fila.getString("clave"), fila.getLong("cantidad"), Long::sum);
        });
        return cantidades;
    }

    private ApoyoConsultado leerConsultado(ResultSet fila, int numero) throws SQLException {
        return new ApoyoConsultado(
                leer(fila, numero),
                fila.getString("entregado_por"),
                Situacion.valueOf(fila.getString("situacion")),
                leerDondeYaEstaba(fila),
                List.of((String[]) fila.getArray("otros_lideres").getArray()),
                leerCenso(fila),
                fila.getBoolean("falta_localidad"),
                fila.getString("localidad_sugerida"),
                CampanasPostgres.leerTerritorio(fila),
                censoDefinitivo);
    }

    private static Procedencia leerDondeYaEstaba(ResultSet fila) throws SQLException {
        LocalDate dia = fila.getObject("ya_entregado_el", LocalDate.class);
        return dia == null ? null : new Procedencia(
                dia, fila.getString("ya_archivo"),
                fila.getObject("ya_hoja", Integer.class), fila.getObject("ya_renglon", Integer.class));
    }

    private static ConsultaCenso leerCenso(ResultSet fila) throws SQLException {
        String resultado = fila.getString("censo_resultado");
        return resultado == null ? null : new ConsultaCenso(
                fila.getObject("campana_id", UUID.class), new Cedula(fila.getString("cedula")),
                ConsultaCenso.Resultado.valueOf(resultado),
                fila.getString("censo_departamento"), fila.getString("censo_municipio"),
                fila.getString("censo_puesto"), fila.getString("censo_direccion"), fila.getString("censo_mesa"),
                fila.getString("censo_novedad"), fila.getString("censo_consultado_por"),
                Fechas.leer(fila, "censo_consultado_en"));
    }

    private static String numero(Apoyo apoyo) {
        return apoyo.cedula() == null ? null : apoyo.cedula().numero();
    }

    private Apoyo leer(ResultSet fila, int numero) throws SQLException {
        String cedula = fila.getString("cedula");
        return new Apoyo(
                fila.getObject("id", UUID.class),
                fila.getObject("campana_id", UUID.class),
                fila.getObject("renglon_id", UUID.class),
                fila.getObject("lider_id", UUID.class),
                cedula == null ? null : new Cedula(cedula),
                fila.getString("nombre"),
                fila.getString("celular"),
                fila.getString("puesto_reportado"),
                fila.getString("cedula_leida"),
                fila.getString("nombre_leido"),
                Origen.valueOf(fila.getString("origen")),
                new Procedencia(
                        fila.getObject("entregado_el", LocalDate.class), fila.getString("archivo"),
                        fila.getObject("hoja", Integer.class), fila.getObject("renglon", Integer.class)),
                fila.getObject("documento_id", UUID.class),
                fila.getString("motivo_revision"),
                fila.getString("cedula_mal_escrita"),
                EstadoApoyo.valueOf(fila.getString("estado")),
                fila.getString("motivo_descarte"),
                Fechas.leer(fila, "creado_en"),
                Fechas.leer(fila, "revisado_en"));
    }
}
