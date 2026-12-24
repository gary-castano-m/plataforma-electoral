package co.plataformaelectoral.infraestructura.persistencia;

import java.sql.ResultSet;
import java.sql.SQLException;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

import org.springframework.dao.DuplicateKeyException;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Repository;

import co.plataformaelectoral.aplicacion.ApoyoConsultado;
import co.plataformaelectoral.aplicacion.FiltroApoyos;
import co.plataformaelectoral.aplicacion.ResumenLider;
import co.plataformaelectoral.aplicacion.puertos.Apoyos;
import co.plataformaelectoral.dominio.Apoyo;
import co.plataformaelectoral.dominio.Cedula;
import co.plataformaelectoral.dominio.EstadoApoyo;
import co.plataformaelectoral.dominio.Origen;
import co.plataformaelectoral.dominio.ReglaIncumplida;

@Repository
class ApoyosPostgres implements Apoyos {

    /** Un apoyo confirmado es repetido si en la campaña hay otro confirmado con esa cédula que llegó antes. */
    private static final String ES_REPETIDO = """
            (a.estado = 'CONFIRMADO' and exists (
                select 1 from apoyo previo
                where previo.campana_id = a.campana_id
                  and previo.cedula = a.cedula
                  and previo.estado = 'CONFIRMADO'
                  and (previo.creado_en, previo.id) < (a.creado_en, a.id)))
            """;

    private final JdbcClient jdbc;

    ApoyosPostgres(JdbcClient jdbc) {
        this.jdbc = jdbc;
    }

    @Override
    public void guardar(Apoyo apoyo) {
        try {
            jdbc.sql("""
                    insert into apoyo (id, campana_id, lider_id, cedula, nombre, cedula_leida, nombre_leido,
                                       origen, estado, creado_en, revisado_en)
                    values (:id, :campanaId, :liderId, :cedula, :nombre, :cedulaLeida, :nombreLeido,
                            :origen, :estado, :creadoEn, :revisadoEn)
                    """)
                    .param("id", apoyo.id())
                    .param("campanaId", apoyo.campanaId())
                    .param("liderId", apoyo.liderId())
                    .param("cedula", numero(apoyo))
                    .param("nombre", apoyo.nombre())
                    .param("cedulaLeida", apoyo.cedulaLeida())
                    .param("nombreLeido", apoyo.nombreLeido())
                    .param("origen", apoyo.origen().name())
                    .param("estado", apoyo.estado().name())
                    .param("creadoEn", Fechas.aBaseDeDatos(apoyo.creadoEn()))
                    .param("revisadoEn", Fechas.aBaseDeDatos(apoyo.revisadoEn()))
                    .update();
        } catch (DuplicateKeyException e) {
            throw yaLaTiene();
        }
    }

    @Override
    public void guardarRevision(Apoyo apoyo) {
        int cambiados;
        try {
            // Si dos personas revisan el mismo apoyo a la vez, solo la primera encuentra POR_REVISAR.
            cambiados = jdbc.sql("""
                    update apoyo
                    set cedula = :cedula, nombre = :nombre, estado = :estado, revisado_en = :revisadoEn
                    where campana_id = :campanaId and id = :id and estado = 'POR_REVISAR'
                    """)
                    .param("cedula", numero(apoyo))
                    .param("nombre", apoyo.nombre())
                    .param("estado", apoyo.estado().name())
                    .param("revisadoEn", Fechas.aBaseDeDatos(apoyo.revisadoEn()))
                    .param("campanaId", apoyo.campanaId())
                    .param("id", apoyo.id())
                    .update();
        } catch (DuplicateKeyException e) {
            throw yaLaTiene();
        }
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
    public List<ApoyoConsultado> listar(UUID campanaId, FiltroApoyos filtro) {
        String estado = filtro.estado() == null ? null : filtro.estado().name();
        return jdbc.sql("select a.*, " + ES_REPETIDO + """
                 as repetido
                from apoyo a
                where a.campana_id = :campanaId
                  and (cast(:liderId as uuid) is null or a.lider_id = :liderId)
                  and (cast(:estado as text) is null or a.estado = :estado)
                order by a.creado_en, a.id
                limit :tamano offset :saltar
                """)
                .param("campanaId", campanaId)
                .param("liderId", filtro.liderId())
                .param("estado", estado)
                .param("tamano", filtro.tamano())
                .param("saltar", (long) filtro.pagina() * filtro.tamano())
                .query((fila, numero) -> new ApoyoConsultado(leer(fila, numero), fila.getBoolean("repetido")))
                .list();
    }

    @Override
    public List<ResumenLider> resumirPorLider(UUID campanaId) {
        return jdbc.sql("""
                with marcados as (
                    select a.lider_id, a.estado,
                """ + ES_REPETIDO + """
                     as repetido
                    from apoyo a
                    where a.campana_id = :campanaId
                )
                select l.id, l.nombre, l.lider_padre_id,
                       count(*) filter (where m.estado = 'CONFIRMADO' and not m.repetido) as cuentan,
                       count(*) filter (where m.repetido) as repetidos,
                       count(*) filter (where m.estado = 'POR_REVISAR') as por_revisar,
                       count(*) filter (where m.estado = 'DESCARTADO') as descartados
                from lider l
                left join marcados m on m.lider_id = l.id
                where l.campana_id = :campanaId
                group by l.id, l.nombre, l.lider_padre_id
                order by cuentan desc, l.nombre, l.id
                """)
                .param("campanaId", campanaId)
                .query((fila, numero) -> new ResumenLider(
                        fila.getObject("id", UUID.class),
                        fila.getString("nombre"),
                        fila.getObject("lider_padre_id", UUID.class),
                        fila.getLong("cuentan"),
                        fila.getLong("repetidos"),
                        fila.getLong("por_revisar"),
                        fila.getLong("descartados")))
                .list();
    }

    private static ReglaIncumplida yaLaTiene() {
        return ReglaIncumplida.conflicto("Este líder ya tiene un apoyo confirmado con esa cédula.");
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
                fila.getString("cedula_leida"),
                fila.getString("nombre_leido"),
                Origen.valueOf(fila.getString("origen")),
                EstadoApoyo.valueOf(fila.getString("estado")),
                Fechas.leer(fila, "creado_en"),
                Fechas.leer(fila, "revisado_en"));
    }
}
