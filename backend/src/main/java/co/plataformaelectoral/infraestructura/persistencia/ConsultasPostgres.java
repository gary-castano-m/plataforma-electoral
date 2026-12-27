package co.plataformaelectoral.infraestructura.persistencia;

import java.time.Instant;
import java.util.List;
import java.util.UUID;

import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Repository;

import co.plataformaelectoral.aplicacion.PersonaPorConsultar;
import co.plataformaelectoral.aplicacion.puertos.Consultas;
import co.plataformaelectoral.dominio.ConsultaCenso;

@Repository
class ConsultasPostgres implements Consultas {

    private final JdbcClient jdbc;

    ConsultasPostgres(JdbcClient jdbc) {
        this.jdbc = jdbc;
    }

    @Override
    public void guardar(ConsultaCenso c) {
        jdbc.sql("""
                insert into consulta_censo (campana_id, cedula, resultado, departamento, municipio, puesto, direccion,
                                            mesa, novedad, consultado_por, consultado_en)
                values (:campanaId, :cedula, :resultado, :departamento, :municipio, :puesto, :direccion,
                        :mesa, :novedad, :consultadoPor, :consultadoEn)
                on conflict (campana_id, cedula) do update
                set resultado = excluded.resultado, departamento = excluded.departamento,
                    municipio = excluded.municipio, puesto = excluded.puesto, direccion = excluded.direccion,
                    mesa = excluded.mesa, novedad = excluded.novedad,
                    consultado_por = excluded.consultado_por, consultado_en = excluded.consultado_en
                """)
                .param("campanaId", c.campanaId())
                .param("cedula", c.cedula().numero())
                .param("resultado", c.resultado().name())
                .param("departamento", c.departamento())
                .param("municipio", c.municipio())
                .param("puesto", c.puesto())
                .param("direccion", c.direccion())
                .param("mesa", c.mesa())
                .param("novedad", c.novedad())
                .param("consultadoPor", c.consultadoPor())
                .param("consultadoEn", Fechas.aBaseDeDatos(c.consultadoEn()))
                .update();
    }

    @Override
    public void borrarSinApoyo(UUID campanaId) {
        jdbc.sql("""
                delete from consulta_censo c
                where c.campana_id = :campanaId and not exists (
                    select 1 from apoyo a
                    where a.campana_id = c.campana_id and a.cedula = c.cedula and a.estado = 'CONFIRMADO')
                """)
                .param("campanaId", campanaId)
                .update();
    }

    @Override
    public void ubicarPuesto(UUID campanaId, String municipio, String puesto, String localidad) {
        jdbc.sql("""
                insert into localidad_del_puesto (campana_id, municipio, puesto, localidad)
                values (:campanaId, :municipio, :puesto, :localidad)
                on conflict (campana_id, municipio, puesto) do update set localidad = excluded.localidad
                """)
                .param("campanaId", campanaId)
                .param("municipio", municipio)
                .param("puesto", puesto)
                .param("localidad", localidad)
                .update();
    }

    @Override
    public List<PersonaPorConsultar> pendientes(UUID campanaId, int cuantas, Instant desde) {
        return jdbc.sql("""
                select a.cedula, array_agg(distinct a.nombre) as nombres,
                       coalesce(array_agg(distinct a.puesto_reportado) filter (where a.puesto_reportado is not null), '{}')
                           as puestos
                from apoyo a
                where a.campana_id = :campanaId and a.estado = 'CONFIRMADO'
                  and not exists (
                      select 1 from consulta_censo c where c.campana_id = a.campana_id and c.cedula = a.cedula
                        and (cast(:desde as timestamptz) is null or c.consultado_en >= :desde))
                group by a.cedula
                order by min(row(a.entregado_el, a.creado_en, a.id))
                limit :cuantas
                """)
                .param("campanaId", campanaId)
                .param("cuantas", cuantas)
                .param("desde", Fechas.aBaseDeDatos(desde))
                .query((fila, numero) -> new PersonaPorConsultar(
                        fila.getString("cedula"),
                        List.of((String[]) fila.getArray("nombres").getArray()),
                        List.of((String[]) fila.getArray("puestos").getArray())))
                .list();
    }
}
