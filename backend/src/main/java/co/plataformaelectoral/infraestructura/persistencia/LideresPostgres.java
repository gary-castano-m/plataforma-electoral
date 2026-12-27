package co.plataformaelectoral.infraestructura.persistencia;

import java.sql.ResultSet;
import java.sql.SQLException;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Repository;

import co.plataformaelectoral.aplicacion.LiderEnDosCampanas;
import co.plataformaelectoral.aplicacion.LiderEnDosCampanas.Aparicion;
import co.plataformaelectoral.aplicacion.LiderEnDosCampanas.Certeza;
import co.plataformaelectoral.aplicacion.puertos.Lideres;
import co.plataformaelectoral.dominio.Cedula;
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
                insert into lider (id, campana_id, nombre, cedula, lider_padre_id, grupo_id, creado_en)
                values (:id, :campanaId, :nombre, :cedula, :liderPadreId, :grupoId, :creadoEn)
                """)
                .param("id", lider.id())
                .param("campanaId", lider.campanaId())
                .param("nombre", lider.nombre())
                .param("cedula", numero(lider))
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
    public void actualizarCedula(Lider lider) {
        jdbc.sql("update lider set cedula = :cedula where campana_id = :campanaId and id = :id")
                .param("cedula", numero(lider))
                .param("campanaId", lider.campanaId())
                .param("id", lider.id())
                .update();
    }

    @Override
    public List<LiderEnDosCampanas> enDosCampanas() {
        return jdbc.sql("""
                select * from lider_en_campanas_rivales
                order by misma_cedula desc, un_nombre, una_campana, otra_campana, un_lider_id, otro_lider_id
                """)
                .query((fila, numero) -> new LiderEnDosCampanas(
                        fila.getBoolean("misma_cedula") ? Certeza.SEGURA : Certeza.POSIBLE,
                        CampanasPostgres.leerTerritorio(fila),
                        new Aparicion(
                                fila.getObject("una_campana_id", UUID.class), fila.getString("una_campana"),
                                fila.getObject("un_lider_id", UUID.class), fila.getString("un_nombre"),
                                fila.getLong("unos_registros")),
                        new Aparicion(
                                fila.getObject("otra_campana_id", UUID.class), fila.getString("otra_campana"),
                                fila.getObject("otro_lider_id", UUID.class), fila.getString("otro_nombre"),
                                fila.getLong("otros_registros"))))
                .list();
    }

    private static String numero(Lider lider) {
        return lider.cedula() == null ? null : lider.cedula().numero();
    }

    @Override
    public Optional<Lider> buscar(UUID campanaId, UUID id) {
        return jdbc.sql("select * from lider where campana_id = :campanaId and id = :id")
                .param("campanaId", campanaId)
                .param("id", id)
                .query(this::leer)
                .optional();
    }

    @Override
    public List<Lider> listar(UUID campanaId) {
        return jdbc.sql("select * from lider where campana_id = :campanaId order by nombre, id")
                .param("campanaId", campanaId)
                .query(this::leer)
                .list();
    }

    private Lider leer(ResultSet fila, int numero) throws SQLException {
        String cedula = fila.getString("cedula");
        return new Lider(
                fila.getObject("id", UUID.class),
                fila.getObject("campana_id", UUID.class),
                fila.getString("nombre"),
                cedula == null ? null : new Cedula(cedula),
                fila.getObject("lider_padre_id", UUID.class),
                fila.getObject("grupo_id", UUID.class),
                Fechas.leer(fila, "creado_en"));
    }
}
