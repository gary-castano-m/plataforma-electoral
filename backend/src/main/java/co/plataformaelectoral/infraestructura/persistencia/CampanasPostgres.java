package co.plataformaelectoral.infraestructura.persistencia;

import java.sql.ResultSet;
import java.sql.SQLException;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Repository;

import co.plataformaelectoral.aplicacion.puertos.Campanas;
import co.plataformaelectoral.dominio.Campana;
import co.plataformaelectoral.dominio.EstadoCampana;
import co.plataformaelectoral.dominio.Territorio;

@Repository
class CampanasPostgres implements Campanas {

    private final JdbcClient jdbc;

    CampanasPostgres(JdbcClient jdbc) {
        this.jdbc = jdbc;
    }

    @Override
    public void guardar(Campana campana) {
        jdbc.sql("insert into campana (id, nombre, estado, creada_en) values (:id, :nombre, :estado, :creadaEn)")
                .param("id", campana.id())
                .param("nombre", campana.nombre())
                .param("estado", campana.estado().name())
                .param("creadaEn", Fechas.aBaseDeDatos(campana.creadaEn()))
                .update();
    }

    @Override
    public void actualizarEstado(Campana campana) {
        jdbc.sql("update campana set estado = :estado where id = :id")
                .param("estado", campana.estado().name())
                .param("id", campana.id())
                .update();
    }

    @Override
    public void actualizarTerritorio(Campana campana) {
        Territorio t = campana.territorio();
        jdbc.sql("""
                update campana set cargo = :cargo, departamento = :departamento, municipio = :municipio,
                                   localidad = :localidad
                where id = :id
                """)
                .param("cargo", t.cargo().name())
                .param("departamento", t.departamento())
                .param("municipio", t.municipio())
                .param("localidad", t.localidad())
                .param("id", campana.id())
                .update();
    }

    @Override
    public Optional<Campana> buscar(UUID id) {
        return jdbc.sql("select * from campana where id = :id").param("id", id).query(this::leer).optional();
    }

    @Override
    public Optional<Campana> buscarParaEscribirEnElla(UUID id) {
        // "for share" deja que muchos registren apoyos a la vez, pero hace esperar a quien quiera cerrar la campaña.
        return jdbc.sql("select * from campana where id = :id for share")
                .param("id", id).query(this::leer).optional();
    }

    @Override
    public Optional<Campana> buscarParaCambiarEstado(UUID id) {
        return jdbc.sql("select * from campana where id = :id for update")
                .param("id", id).query(this::leer).optional();
    }

    @Override
    public List<Campana> listar() {
        return jdbc.sql("select * from campana order by creada_en, id").query(this::leer).list();
    }

    private Campana leer(ResultSet fila, int numero) throws SQLException {
        return new Campana(
                fila.getObject("id", UUID.class),
                fila.getString("nombre"),
                EstadoCampana.valueOf(fila.getString("estado")),
                leerTerritorio(fila),
                Fechas.leer(fila, "creada_en"));
    }

    /** También sirve para cualquier consulta que traiga las columnas de la campaña. */
    static Territorio leerTerritorio(ResultSet fila) throws SQLException {
        String cargo = fila.getString("cargo");
        return cargo == null ? null : new Territorio(
                Territorio.Cargo.valueOf(cargo), fila.getString("departamento"), fila.getString("municipio"),
                fila.getString("localidad"));
    }
}
