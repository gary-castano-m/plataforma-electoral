package co.plataformaelectoral.infraestructura.persistencia;

import java.sql.ResultSet;
import java.sql.SQLException;
import java.time.Instant;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;

import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Repository;

import co.plataformaelectoral.aplicacion.puertos.Usuarios;
import co.plataformaelectoral.dominio.Rol;
import co.plataformaelectoral.dominio.Usuario;

@Repository
class UsuariosPostgres implements Usuarios {

    private static final String CONSULTA = """
            select usuario.*, array(select campana_id from usuario_campana where usuario_id = usuario.id) as campanas
            from usuario
            """;

    private final JdbcClient jdbc;

    UsuariosPostgres(JdbcClient jdbc) {
        this.jdbc = jdbc;
    }

    @Override
    public void guardar(Usuario usuario, String claveCifrada) {
        jdbc.sql("""
                insert into usuario (id, usuario, nombre, rol, clave, activo, debe_cambiar_clave, version, creado_en)
                values (:id, :usuario, :nombre, :rol, :clave, :activo, :debeCambiarClave, :version, :creadoEn)
                """)
                .param("id", usuario.id())
                .param("usuario", usuario.usuario())
                .param("nombre", usuario.nombre())
                .param("rol", usuario.rol().name())
                .param("clave", claveCifrada)
                .param("activo", usuario.activo())
                .param("debeCambiarClave", usuario.debeCambiarClave())
                .param("version", usuario.version())
                .param("creadoEn", Fechas.aBaseDeDatos(usuario.creadoEn()))
                .update();
        guardarCampanas(usuario);
    }

    @Override
    public void actualizar(Usuario usuario) {
        jdbc.sql("""
                update usuario set usuario = :usuario, nombre = :nombre, rol = :rol, activo = :activo, version = :version
                where id = :id
                """)
                .param("usuario", usuario.usuario())
                .param("nombre", usuario.nombre())
                .param("rol", usuario.rol().name())
                .param("activo", usuario.activo())
                .param("version", usuario.version())
                .param("id", usuario.id())
                .update();
        jdbc.sql("delete from usuario_campana where usuario_id = :id").param("id", usuario.id()).update();
        guardarCampanas(usuario);
    }

    private void guardarCampanas(Usuario usuario) {
        for (UUID campana : usuario.campanas()) {
            jdbc.sql("insert into usuario_campana (usuario_id, campana_id) values (:usuario, :campana)")
                    .param("usuario", usuario.id()).param("campana", campana).update();
        }
    }

    @Override
    public void cambiarClave(Usuario usuario, String claveCifrada) {
        jdbc.sql("""
                update usuario set clave = :clave, debe_cambiar_clave = :debeCambiarClave, version = :version,
                                   fallos = 0, bloqueado_hasta = null
                where id = :id
                """)
                .param("clave", claveCifrada)
                .param("debeCambiarClave", usuario.debeCambiarClave())
                .param("version", usuario.version())
                .param("id", usuario.id())
                .update();
    }

    @Override
    public Optional<Usuario> buscar(UUID id) {
        return jdbc.sql(CONSULTA + "where id = :id").param("id", id).query(UsuariosPostgres::leer).optional();
    }

    @Override
    public Optional<Credencial> buscarParaEntrar(String usuario) {
        return jdbc.sql(CONSULTA + "where usuario = :usuario for update of usuario")
                .param("usuario", usuario).query(UsuariosPostgres::leerCredencial).optional();
    }

    @Override
    public Optional<Credencial> buscarParaCambiarClave(UUID id) {
        return jdbc.sql(CONSULTA + "where id = :id for update of usuario")
                .param("id", id).query(UsuariosPostgres::leerCredencial).optional();
    }

    @Override
    public Optional<Usuario> administrador() {
        return jdbc.sql(CONSULTA + "where rol = 'ADMINISTRADOR'").query(UsuariosPostgres::leer).optional();
    }

    @Override
    public List<Usuario> listar() {
        return jdbc.sql(CONSULTA + "order by activo desc, lower(nombre), id").query(UsuariosPostgres::leer).list();
    }

    @Override
    public void anotarFallo(UUID id, int fallos, Instant bloqueadoHasta) {
        jdbc.sql("update usuario set fallos = :fallos, bloqueado_hasta = :hasta where id = :id")
                .param("fallos", fallos)
                .param("hasta", Fechas.aBaseDeDatos(bloqueadoHasta))
                .param("id", id)
                .update();
    }

    @Override
    public void anotarEntrada(UUID id, Instant cuando) {
        jdbc.sql("""
                update usuario set fallos = 0, bloqueado_hasta = null, ultima_entrada_en = :cuando where id = :id
                """)
                .param("cuando", Fechas.aBaseDeDatos(cuando)).param("id", id).update();
    }

    private static Credencial leerCredencial(ResultSet fila, int numero) throws SQLException {
        return new Credencial(leer(fila, numero), fila.getString("clave"), fila.getInt("fallos"),
                Fechas.leer(fila, "bloqueado_hasta"));
    }

    private static Usuario leer(ResultSet fila, int numero) throws SQLException {
        return new Usuario(
                fila.getObject("id", UUID.class),
                fila.getString("usuario"),
                fila.getString("nombre"),
                Rol.valueOf(fila.getString("rol")),
                Set.of((UUID[]) fila.getArray("campanas").getArray()),
                fila.getBoolean("activo"),
                fila.getBoolean("debe_cambiar_clave"),
                fila.getInt("version"),
                Fechas.leer(fila, "ultima_entrada_en"),
                Fechas.leer(fila, "creado_en"));
    }
}
