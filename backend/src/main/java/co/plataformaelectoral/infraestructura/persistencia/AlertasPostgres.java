package co.plataformaelectoral.infraestructura.persistencia;

import java.sql.ResultSet;
import java.sql.SQLException;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Repository;

import co.plataformaelectoral.aplicacion.AlertaEntreRivales;
import co.plataformaelectoral.aplicacion.AlertaEntreRivales.Aparicion;
import co.plataformaelectoral.aplicacion.Parecido;
import co.plataformaelectoral.aplicacion.PersonaEnComun;
import co.plataformaelectoral.aplicacion.puertos.Alertas;

@Repository
class AlertasPostgres implements Alertas {

    private final JdbcClient jdbc;

    AlertasPostgres(JdbcClient jdbc) {
        this.jdbc = jdbc;
    }

    @Override
    public List<AlertaEntreRivales> listar(boolean tambienAtendidas) {
        return jdbc.sql("""
                select * from alerta_entre_rivales
                where :tambienAtendidas or not atendida
                order by atendida, una_sin_cargo or otra_sin_cargo, array_position(array['MISMO_LIDER', 'POSIBLE_MISMO_LIDER', 'PERSONAS_EN_COMUN'], tipo),
                         personas desc, un_nombre, un_lider_id, otro_lider_id
                """)
                .param("tambienAtendidas", tambienAtendidas)
                .query(this::leer)
                .list();
    }

    @Override
    public Optional<AlertaEntreRivales> buscar(UUID unLiderId, UUID otroLiderId) {
        return jdbc.sql("select * from alerta_entre_rivales where un_lider_id = :uno and otro_lider_id = :otro")
                .param("uno", unLiderId)
                .param("otro", otroLiderId)
                .query(this::leer)
                .optional();
    }

    @Override
    public void atender(AlertaEntreRivales alerta, String nota, Instant ahora) {
        jdbc.sql("""
                insert into alerta_atendida (un_lider_id, otro_lider_id, tipo, personas, nota, atendida_en)
                values (:uno, :otro, :tipo, :personas, :nota, :ahora)
                on conflict (un_lider_id, otro_lider_id) do update
                set tipo = excluded.tipo, personas = excluded.personas, nota = excluded.nota,
                    atendida_en = excluded.atendida_en
                """)
                .param("uno", alerta.una().liderId())
                .param("otro", alerta.otra().liderId())
                .param("tipo", alerta.tipo().name())
                .param("personas", alerta.personasEnComun())
                .param("nota", nota)
                .param("ahora", Fechas.aBaseDeDatos(ahora))
                .update();
    }

    @Override
    public List<PersonaEnComun> personas(UUID unLiderId, UUID otroLiderId) {
        return jdbc.sql("""
                select a.cedula, min(a.nombre) as un_nombre, min(b.nombre) as otro_nombre
                from apoyo a
                join apoyo b on b.cedula = a.cedula and b.lider_id = :otro and b.estado = 'CONFIRMADO'
                where a.lider_id = :uno and a.estado = 'CONFIRMADO'
                group by a.cedula
                order by un_nombre, a.cedula
                """)
                .param("uno", unLiderId)
                .param("otro", otroLiderId)
                .query((fila, numero) -> new PersonaEnComun(
                        fila.getString("cedula"), fila.getString("un_nombre"), fila.getString("otro_nombre")))
                .list();
    }

    private AlertaEntreRivales leer(ResultSet fila, int numero) throws SQLException {
        List<String> faltaCargo = new ArrayList<>();
        if (fila.getBoolean("una_sin_cargo")) {
            faltaCargo.add(fila.getString("una_campana"));
        }
        if (fila.getBoolean("otra_sin_cargo")) {
            faltaCargo.add(fila.getString("otra_campana"));
        }
        return new AlertaEntreRivales(
                AlertaEntreRivales.Tipo.valueOf(fila.getString("tipo")),
                fila.getString("motivo") == null ? null : Parecido.valueOf(fila.getString("motivo")),
                faltaCargo.isEmpty() ? CampanasPostgres.leerTerritorio(fila) : null,
                faltaCargo,
                new Aparicion(
                        fila.getObject("una_campana_id", UUID.class), fila.getString("una_campana"),
                        fila.getObject("un_lider_id", UUID.class), fila.getString("un_nombre"),
                        fila.getLong("unos_registros")),
                new Aparicion(
                        fila.getObject("otra_campana_id", UUID.class), fila.getString("otra_campana"),
                        fila.getObject("otro_lider_id", UUID.class), fila.getString("otro_nombre"),
                        fila.getLong("otros_registros")),
                fila.getLong("personas"),
                fila.getBoolean("atendida"),
                fila.getString("nota"),
                Fechas.leer(fila, "atendida_en"));
    }
}
