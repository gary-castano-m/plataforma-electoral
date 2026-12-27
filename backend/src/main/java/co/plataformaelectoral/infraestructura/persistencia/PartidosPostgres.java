package co.plataformaelectoral.infraestructura.persistencia;

import java.util.List;
import java.util.Optional;

import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Repository;

import co.plataformaelectoral.aplicacion.puertos.Partidos;
import co.plataformaelectoral.dominio.Partido;

@Repository
class PartidosPostgres implements Partidos {

    private final JdbcClient jdbc;

    PartidosPostgres(JdbcClient jdbc) {
        this.jdbc = jdbc;
    }

    @Override
    public List<Partido> vigentes() {
        return jdbc.sql("select codigo, nombre, color, nota from partido where vigente order by nombre")
                .query(Partido.class).list();
    }

    @Override
    public Optional<Partido> buscar(String codigo) {
        return jdbc.sql("select codigo, nombre, color, nota from partido where codigo = :codigo")
                .param("codigo", codigo).query(Partido.class).optional();
    }
}
