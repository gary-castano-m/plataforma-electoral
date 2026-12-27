package co.plataformaelectoral.infraestructura.persistencia;

import java.util.List;

import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Repository;

import co.plataformaelectoral.aplicacion.puertos.Puestos;
import co.plataformaelectoral.dominio.PuestoVotacion;

@Repository
class PuestosPostgres implements Puestos {

    private final JdbcClient jdbc;

    PuestosPostgres(JdbcClient jdbc) {
        this.jdbc = jdbc;
    }

    @Override
    public String eleccionVigente() {
        return jdbc.sql("select eleccion from lista_de_puestos where vigente").query(String.class).single();
    }

    @Override
    public List<PuestoVotacion> buscar(String municipio, String nombre) {
        return jdbc.sql("""
                select p.* from puesto_votacion p
                join lista_de_puestos l on l.eleccion = p.eleccion and l.vigente
                where (cast(:municipio as text) is null or p.municipio_clave = clave_lugar(:municipio))
                  and (cast(:nombre as text) is null or strpos(p.puesto_clave, clave_nombre(:nombre)) > 0)
                order by p.municipio, p.localidad_o_comuna nulls last, p.puesto
                """)
                .param("municipio", municipio)
                .param("nombre", nombre)
                .query((fila, numero) -> new PuestoVotacion(
                        fila.getString("codigo_dane"), fila.getString("municipio"),
                        fila.getString("municipio_registraduria"), fila.getString("zona"),
                        fila.getString("codigo_puesto"), fila.getString("puesto"),
                        fila.getString("localidad_o_comuna"), fila.getString("direccion"),
                        fila.getBigDecimal("latitud"), fila.getBigDecimal("longitud"),
                        fila.getString("por_comprobar")))
                .list();
    }
}
