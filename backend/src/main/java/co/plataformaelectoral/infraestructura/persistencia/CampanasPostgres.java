package co.plataformaelectoral.infraestructura.persistencia;

import java.sql.ResultSet;
import java.sql.SQLException;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Repository;

import co.plataformaelectoral.aplicacion.puertos.Campanas;
import co.plataformaelectoral.dominio.Aval;
import co.plataformaelectoral.dominio.Campana;
import co.plataformaelectoral.dominio.EstadoCampana;
import co.plataformaelectoral.dominio.Partido;
import co.plataformaelectoral.dominio.Territorio;

@Repository
class CampanasPostgres implements Campanas {

    private static final String CONSULTA = """
            select campana.*, partido.nombre as partido_nombre, partido.color as partido_color,
                   partido.nota as partido_nota
            from campana left join partido on partido.codigo = campana.partido_codigo
            """;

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
    public void actualizarFicha(Campana campana) {
        Territorio t = campana.territorio();
        Aval aval = campana.aval();
        jdbc.sql("""
                update campana set nombre = :nombre, candidato = :candidato, cargo = :cargo,
                                   departamento = :departamento, municipio = :municipio, localidad = :localidad,
                                   tipo_aval = :tipoAval, partido_codigo = :partido, agrupacion = :agrupacion,
                                   color = :color
                where id = :id
                """)
                .param("nombre", campana.nombre())
                .param("candidato", campana.candidato())
                .param("cargo", t.cargo().name())
                .param("departamento", t.departamento())
                .param("municipio", t.municipio())
                .param("localidad", t.localidad())
                .param("tipoAval", aval == null ? null : aval.tipo().name())
                .param("partido", aval == null || aval.partido() == null ? null : aval.partido().codigo())
                .param("agrupacion", aval == null ? null : aval.agrupacion())
                .param("color", campana.color())
                .param("id", campana.id())
                .update();
    }

    @Override
    public Optional<Campana> buscar(UUID id) {
        return jdbc.sql(CONSULTA + "where campana.id = :id").param("id", id).query(this::leer).optional();
    }

    @Override
    public Optional<Campana> buscarParaEscribirEnElla(UUID id) {
        // "for share" deja que muchos registren apoyos a la vez, pero hace esperar a quien quiera cerrar la campaña.
        return jdbc.sql(CONSULTA + "where campana.id = :id for share of campana")
                .param("id", id).query(this::leer).optional();
    }

    @Override
    public Optional<Campana> buscarParaCambiarEstado(UUID id) {
        return jdbc.sql(CONSULTA + "where campana.id = :id for update of campana")
                .param("id", id).query(this::leer).optional();
    }

    @Override
    public List<Campana> listar() {
        return jdbc.sql(CONSULTA + "order by campana.creada_en, campana.id").query(this::leer).list();
    }

    @Override
    public boolean compiten(UUID unaId, UUID otraId) {
        // La misma comparación de la vista alerta_entre_rivales.
        return jdbc.sql("""
                select count(distinct concat_ws('|', cargo, clave_lugar(departamento), clave_lugar(municipio),
                                                clave_lugar(localidad))) = 1 and count(*) = 2
                from campana where id in (:una, :otra) and cargo is not null
                """)
                .param("una", unaId).param("otra", otraId).query(Boolean.class).single();
    }

    private Campana leer(ResultSet fila, int numero) throws SQLException {
        return new Campana(
                fila.getObject("id", UUID.class),
                fila.getString("nombre"),
                EstadoCampana.valueOf(fila.getString("estado")),
                fila.getString("candidato"),
                leerTerritorio(fila),
                leerAval(fila),
                fila.getString("color"),
                Fechas.leer(fila, "creada_en"));
    }

    private static Aval leerAval(ResultSet fila) throws SQLException {
        String tipo = fila.getString("tipo_aval");
        if (tipo == null) {
            return null;
        }
        String codigo = fila.getString("partido_codigo");
        return new Aval(
                Aval.Tipo.valueOf(tipo),
                codigo == null ? null : new Partido(codigo, fila.getString("partido_nombre"),
                        fila.getString("partido_color"), fila.getString("partido_nota")),
                fila.getString("agrupacion"));
    }

    /** También sirve para cualquier consulta que traiga las columnas de la campaña. */
    static Territorio leerTerritorio(ResultSet fila) throws SQLException {
        String cargo = fila.getString("cargo");
        return cargo == null ? null : new Territorio(
                Territorio.Cargo.valueOf(cargo), fila.getString("departamento"), fila.getString("municipio"),
                fila.getString("localidad"));
    }
}
