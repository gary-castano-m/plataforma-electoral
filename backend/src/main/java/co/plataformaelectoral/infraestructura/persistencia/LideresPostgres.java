package co.plataformaelectoral.infraestructura.persistencia;

import java.sql.ResultSet;
import java.sql.SQLException;
import java.time.LocalDate;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Repository;

import co.plataformaelectoral.aplicacion.LiderEncontrado;
import co.plataformaelectoral.aplicacion.Parecido;
import co.plataformaelectoral.aplicacion.puertos.Lideres;
import co.plataformaelectoral.dominio.Cedula;
import co.plataformaelectoral.dominio.CodigoLider;
import co.plataformaelectoral.dominio.Lider;

@Repository
class LideresPostgres implements Lideres {

    private final JdbcClient jdbc;

    LideresPostgres(JdbcClient jdbc) {
        this.jdbc = jdbc;
    }

    @Override
    public void guardar(Lider lider) {
        jdbc.sql("""
                insert into lider (id, campana_id, codigo, codigo_propio, nombre, cedula, celular, apodo,
                                   lider_padre_id, grupo_id, creado_en)
                values (:id, :campanaId, :codigo, :codigoPropio, :nombre, :cedula, :celular, :apodo,
                        :liderPadreId, :grupoId, :creadoEn)
                """)
                .param("id", lider.id())
                .param("campanaId", lider.campanaId())
                .param("nombre", lider.nombre())
                .param("codigo", lider.codigo().numero())
                .param("codigoPropio", lider.codigoPropio().numero())
                .param("cedula", numero(lider))
                .param("celular", lider.celular())
                .param("apodo", lider.apodo())
                .param("liderPadreId", lider.liderPadreId())
                .param("grupoId", lider.grupoId())
                .param("creadoEn", Fechas.aBaseDeDatos(lider.creadoEn()))
                .update();
    }

    @Override
    public void actualizarGrupo(Lider lider) {
        jdbc.sql("update lider set grupo_id = :grupoId where campana_id = :campanaId and id = :id")
                .param("grupoId", lider.grupoId())
                .param("campanaId", lider.campanaId())
                .param("id", lider.id())
                .update();
    }

    @Override
    public void actualizarDatos(Lider lider) {
        jdbc.sql("""
                update lider set cedula = :cedula, celular = :celular, apodo = :apodo
                where campana_id = :campanaId and id = :id
                """)
                .param("cedula", numero(lider))
                .param("celular", lider.celular())
                .param("apodo", lider.apodo())
                .param("campanaId", lider.campanaId())
                .param("id", lider.id())
                .update();
    }

    /** Con el nombre se busca también en el apodo, y basta una parte: "juan perez" encuentra a "Juan Carlos Pérez". */
    @Override
    public List<LiderEncontrado> buscarEnElDirectorio(UUID campanaId, String cedula, String celular, String nombre) {
        return jdbc.sql("""
                with buscado as (
                    select cast(:cedula as text) as cedula, cast(:celular as text) as celular,
                           clave_nombre(cast(:nombre as text)) as clave
                ),
                encontrado as (
                    select l.*,
                           case when l.cedula = b.cedula then 'CEDULA'
                                when l.celular = b.celular then 'CELULAR'
                                -- Se busca sin nombre: no hay nada más que comparar.
                                when b.clave is null then null
                                when clave_nombre(l.nombre) = b.clave then 'NOMBRE'
                                when nombre_dentro_de(b.clave, clave_nombre(concat_ws(' ', l.nombre, l.apodo)))
                                    then 'NOMBRE_PARECIDO'
                                else parecido(null, null, clave_nombre(l.nombre), null, null, b.clave)
                           end as motivo,
                           coalesce(l.cedula <> b.cedula, false) as otra_cedula
                    from lider l cross join buscado b
                    where cast(:campanaId as uuid) is null or l.campana_id = :campanaId
                )
                select e.*, k.nombre as campana, p.nombre as trabaja_para, d.entregas, d.ultima
                from encontrado e
                join campana k on k.id = e.campana_id
                left join lider p on p.id = e.lider_padre_id
                cross join lateral (
                    select count(*) as entregas, max(entregado_el) as ultima from documento
                    where campana_id = e.campana_id and lider_id = e.id and retirado_en is null
                ) d
                where e.motivo is not null
                order by array_position(array['CEDULA', 'CELULAR', 'NOMBRE', 'NOMBRE_PARECIDO'], e.motivo),
                         e.otra_cedula, e.nombre, e.creado_en, e.id
                limit 50
                """)
                .param("campanaId", campanaId)
                .param("cedula", cedula)
                .param("celular", celular)
                .param("nombre", nombre)
                .query((fila, numero) -> new LiderEncontrado(
                        leer(fila, numero), fila.getString("campana"), fila.getString("trabaja_para"),
                        Parecido.valueOf(fila.getString("motivo")), fila.getLong("entregas"),
                        fila.getObject("ultima", LocalDate.class), fila.getBoolean("otra_cedula")))
                .list();
    }

    @Override
    public CodigoLider siguienteCodigo() {
        return new CodigoLider(jdbc.sql("select nextval('codigo_de_lider')").query(Long.class).single());
    }

    private static String numero(Lider lider) {
        return lider.cedula() == null ? null : lider.cedula().numero();
    }

    @Override
    public Optional<Lider> buscar(UUID campanaId, UUID id) {
        return jdbc.sql("select * from lider where campana_id = :campanaId and id = :id")
                .param("campanaId", campanaId)
                .param("id", id)
                .query(LideresPostgres::leer)
                .optional();
    }

    @Override
    public List<Lider> listar(UUID campanaId) {
        return jdbc.sql("select * from lider where campana_id = :campanaId order by nombre, id")
                .param("campanaId", campanaId)
                .query(LideresPostgres::leer)
                .list();
    }

    static Lider leer(ResultSet fila, int numero) throws SQLException {
        String cedula = fila.getString("cedula");
        return new Lider(
                fila.getObject("id", UUID.class),
                fila.getObject("campana_id", UUID.class),
                new CodigoLider(fila.getLong("codigo")),
                new CodigoLider(fila.getLong("codigo_propio")),
                fila.getString("nombre"),
                cedula == null ? null : new Cedula(cedula),
                fila.getString("celular"),
                fila.getString("apodo"),
                fila.getObject("lider_padre_id", UUID.class),
                fila.getObject("grupo_id", UUID.class),
                Fechas.leer(fila, "creado_en"));
    }
}
