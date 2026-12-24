package co.plataformaelectoral.infraestructura.persistencia;

import java.sql.ResultSet;
import java.sql.SQLException;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

import org.springframework.dao.DuplicateKeyException;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Repository;

import co.plataformaelectoral.aplicacion.puertos.Grupos;
import co.plataformaelectoral.dominio.Grupo;
import co.plataformaelectoral.dominio.ReglaIncumplida;

@Repository
class GruposPostgres implements Grupos {

    private final JdbcClient jdbc;

    GruposPostgres(JdbcClient jdbc) {
        this.jdbc = jdbc;
    }

    @Override
    public void guardar(Grupo grupo) {
        try {
            jdbc.sql("""
                    insert into grupo (id, campana_id, nombre, creado_en)
                    values (:id, :campanaId, :nombre, :creadoEn)
                    """)
                    .param("id", grupo.id())
                    .param("campanaId", grupo.campanaId())
                    .param("nombre", grupo.nombre())
                    .param("creadoEn", Fechas.aBaseDeDatos(grupo.creadoEn()))
                    .update();
        } catch (DuplicateKeyException e) {
            throw ReglaIncumplida.conflicto("Ya hay un grupo con ese nombre en esta campaña.");
        }
    }

    @Override
    public Optional<Grupo> buscar(UUID campanaId, UUID id) {
        return jdbc.sql("select * from grupo where campana_id = :campanaId and id = :id")
                .param("campanaId", campanaId)
                .param("id", id)
                .query(this::leer)
                .optional();
    }

    @Override
    public List<Grupo> listar(UUID campanaId) {
        return jdbc.sql("select * from grupo where campana_id = :campanaId order by nombre, id")
                .param("campanaId", campanaId)
                .query(this::leer)
                .list();
    }

    private Grupo leer(ResultSet fila, int numero) throws SQLException {
        return new Grupo(
                fila.getObject("id", UUID.class),
                fila.getObject("campana_id", UUID.class),
                fila.getString("nombre"),
                Fechas.leer(fila, "creado_en"));
    }
}
