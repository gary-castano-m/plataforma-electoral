package co.plataformaelectoral.infraestructura.persistencia;

import java.util.List;
import java.util.UUID;

import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Repository;

import co.plataformaelectoral.aplicacion.Actividad;
import co.plataformaelectoral.aplicacion.puertos.Actividades;

@Repository
class ActividadesPostgres implements Actividades {

    private final JdbcClient jdbc;

    ActividadesPostgres(JdbcClient jdbc) {
        this.jdbc = jdbc;
    }

    @Override
    public void anotar(UUID usuarioId, Actividad actividad) {
        jdbc.sql("""
                insert into actividad (usuario_id, campana_id, accion, ruta, ocurrio_en)
                values (:usuario, :campana, :accion, :ruta, :cuando)
                """)
                .param("usuario", usuarioId)
                .param("campana", actividad.campanaId())
                .param("accion", actividad.accion())
                .param("ruta", actividad.ruta())
                .param("cuando", Fechas.aBaseDeDatos(actividad.ocurrioEn()))
                .update();
    }

    @Override
    public List<Actividad> listar(UUID usuarioId, int pagina, int tamano) {
        return jdbc.sql("""
                select actividad.*, campana.nombre as campana
                from actividad left join campana on campana.id = actividad.campana_id
                where usuario_id = :usuario
                order by actividad.id desc limit :tamano offset :desde
                """)
                .param("usuario", usuarioId)
                .param("tamano", tamano)
                .param("desde", (long) pagina * tamano)
                .query((fila, numero) -> new Actividad(
                        fila.getString("accion"), fila.getObject("campana_id", UUID.class), fila.getString("campana"),
                        fila.getString("ruta"), Fechas.leer(fila, "ocurrio_en")))
                .list();
    }
}
