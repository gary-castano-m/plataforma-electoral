package co.plataformaelectoral.infraestructura.persistencia;

import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import java.util.function.Function;
import java.util.stream.Collectors;
import java.util.stream.Stream;

import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Repository;

import co.plataformaelectoral.aplicacion.LiderEnCampana;
import co.plataformaelectoral.aplicacion.Parecido;
import co.plataformaelectoral.aplicacion.PosibleMismoLider;
import co.plataformaelectoral.aplicacion.puertos.Identidades;
import co.plataformaelectoral.dominio.CodigoLider;
import co.plataformaelectoral.dominio.Lider;

@Repository
class IdentidadesPostgres implements Identidades {

    private static final String EN_SU_CAMPANA =
            "select l.*, k.nombre as campana from lider l join campana k on k.id = l.campana_id where ";

    private record Par(Parecido motivo, UUID uno, UUID otro) {
    }

    private final JdbcClient jdbc;

    IdentidadesPostgres(JdbcClient jdbc) {
        this.jdbc = jdbc;
    }

    @Override
    public List<PosibleMismoLider> porAclarar(UUID liderId) {
        List<Par> pares = jdbc.sql("""
                select p.* from lider_por_aclarar p join lider l on l.id = p.un_lider_id
                where cast(:liderId as uuid) is null or :liderId in (p.un_lider_id, p.otro_lider_id)
                order by array_position(array['CEDULA', 'CELULAR', 'NOMBRE', 'NOMBRE_PARECIDO'], p.motivo),
                         l.nombre, p.un_lider_id, p.otro_lider_id
                """)
                .param("liderId", liderId)
                .query((fila, numero) -> new Par(Parecido.valueOf(fila.getString("motivo")),
                        fila.getObject("un_lider_id", UUID.class), fila.getObject("otro_lider_id", UUID.class)))
                .list();
        if (pares.isEmpty()) {
            return List.of();
        }
        List<UUID> ids = pares.stream().flatMap(par -> Stream.of(par.uno(), par.otro())).distinct().toList();
        Map<UUID, LiderEnCampana> porId = jdbc.sql(EN_SU_CAMPANA + "l.id in (:ids)")
                .param("ids", ids)
                .query((fila, numero) -> new LiderEnCampana(LideresPostgres.leer(fila, numero), fila.getString("campana")))
                .stream()
                .collect(Collectors.toMap(l -> l.lider().id(), Function.identity()));
        return pares.stream()
                .map(par -> new PosibleMismoLider(par.motivo(), porId.get(par.uno()), porId.get(par.otro())))
                .toList();
    }

    @Override
    public Optional<Lider> buscar(UUID liderId) {
        return jdbc.sql("select * from lider where id = :id")
                .param("id", liderId).query(LideresPostgres::leer).optional();
    }

    @Override
    public List<LiderEnCampana> conCodigo(CodigoLider codigo) {
        return jdbc.sql(EN_SU_CAMPANA + "l.codigo = :codigo order by l.creado_en, l.id")
                .param("codigo", codigo.numero())
                .query((fila, numero) -> new LiderEnCampana(LideresPostgres.leer(fila, numero), fila.getString("campana")))
                .list();
    }

    @Override
    public void cambiarCodigo(Lider lider) {
        jdbc.sql("update lider set codigo = :codigo where id = :id")
                .param("codigo", lider.codigo().numero()).param("id", lider.id()).update();
    }

    @Override
    public void anotarDistintos(UUID unLiderId, UUID otroLiderId) {
        jdbc.sql("""
                insert into lideres_distintos (un_lider_id, otro_lider_id)
                values (least(:uno, :otro), greatest(:uno, :otro))
                on conflict do nothing
                """)
                .param("uno", unLiderId).param("otro", otroLiderId).update();
    }

    @Override
    public void olvidarDistintos(UUID unLiderId, UUID otroLiderId) {
        jdbc.sql("""
                delete from lideres_distintos
                where un_lider_id = least(:uno, :otro) and otro_lider_id = greatest(:uno, :otro)
                """)
                .param("uno", unLiderId).param("otro", otroLiderId).update();
    }
}
