package co.plataformaelectoral.infraestructura.persistencia;

import java.sql.ResultSet;
import java.sql.SQLException;
import java.time.LocalDate;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;

import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Repository;

import co.plataformaelectoral.aplicacion.ArchivoRepetido;
import co.plataformaelectoral.aplicacion.DocumentoConsultado;
import co.plataformaelectoral.aplicacion.puertos.Documentos;
import co.plataformaelectoral.dominio.Documento;
import co.plataformaelectoral.dominio.Procedencia;
import co.plataformaelectoral.dominio.ReglaIncumplida;
import co.plataformaelectoral.dominio.TipoDocumento;

@Repository
class DocumentosPostgres implements Documentos {

    /** Busca si el mismo líder ya había subido ese contenido. Los retirados no cuentan: es como si no hubieran venido. */
    private static final String COMPARADOS = """
            select d.*, l.nombre as entregado_por,
                   (select anterior.entregado_el from documento anterior
                    where d.retirado_en is null and anterior.retirado_en is null
                      and anterior.campana_id = d.campana_id and anterior.lider_id = d.lider_id
                      and anterior.huella = d.huella
                      and (anterior.creado_en, anterior.id) < (d.creado_en, d.id)
                    order by anterior.creado_en, anterior.id
                    limit 1) as ya_entregado_el,
                   (select count(*) from apoyo a
                    where a.campana_id = d.campana_id and a.documento_id = d.id) as registros
            from documento d
            join lider l on l.id = d.lider_id
            where d.campana_id = :campanaId
            """;

    private final JdbcClient jdbc;

    DocumentosPostgres(JdbcClient jdbc) {
        this.jdbc = jdbc;
    }

    @Override
    public void guardar(Documento documento) {
        jdbc.sql("""
                insert into documento (id, campana_id, listado_id, lider_id, entregado_el, recibido_por, nombre, tipo, tamano, huella,
                                       creado_en)
                values (:id, :campanaId, :listadoId, :liderId, :entregadoEl, :recibidoPor, :nombre, :tipo, :tamano, :huella,
                        :creadoEn)
                """)
                .param("id", documento.id())
                .param("campanaId", documento.campanaId())
                .param("listadoId", documento.listadoId())
                .param("liderId", documento.liderId())
                .param("entregadoEl", documento.entregadoEl())
                .param("recibidoPor", documento.recibidoPor())
                .param("nombre", documento.nombre())
                .param("tipo", documento.tipo().name())
                .param("tamano", documento.tamano())
                .param("huella", documento.huella())
                .param("creadoEn", Fechas.aBaseDeDatos(documento.creadoEn()))
                .update();
    }

    @Override
    public void guardarLectura(Documento documento) {
        int cambiados = jdbc.sql("""
                update documento set leido_en = :leidoEn
                where campana_id = :campanaId and id = :id and leido_en is null and retirado_en is null
                """)
                .param("leidoEn", Fechas.aBaseDeDatos(documento.leidoEn()))
                .param("campanaId", documento.campanaId())
                .param("id", documento.id())
                .update();
        if (cambiados == 0) {
            throw ReglaIncumplida.conflicto("Otra persona acaba de leer o de retirar este documento.");
        }
    }

    @Override
    public void guardarRetiro(Documento documento) {
        int cambiados = jdbc.sql("""
                update documento set retirado_en = :retiradoEn, motivo_retiro = :motivo
                where campana_id = :campanaId and id = :id and retirado_en is null
                """)
                .param("retiradoEn", Fechas.aBaseDeDatos(documento.retiradoEn()))
                .param("motivo", documento.motivoRetiro())
                .param("campanaId", documento.campanaId())
                .param("id", documento.id())
                .update();
        if (cambiados == 0) {
            throw ReglaIncumplida.conflicto("Este documento ya estaba retirado.");
        }
    }

    @Override
    public Optional<DocumentoConsultado> buscar(UUID campanaId, UUID id) {
        return jdbc.sql(COMPARADOS + " and d.id = :id")
                .param("campanaId", campanaId)
                .param("id", id)
                .query(this::leer)
                .optional();
    }

    @Override
    public List<DocumentoConsultado> listar(UUID campanaId, UUID liderId, int pagina, int tamano) {
        return jdbc.sql(COMPARADOS + """
                  and (cast(:liderId as uuid) is null or d.lider_id = :liderId)
                order by d.entregado_el desc, d.creado_en desc, d.id
                limit :tamano offset :saltar
                """)
                .param("campanaId", campanaId)
                .param("liderId", liderId)
                .param("tamano", tamano)
                .param("saltar", (long) pagina * tamano)
                .query(this::leer)
                .list();
    }

    @Override
    public List<ArchivoRepetido> repetidos(UUID campanaId, Set<UUID> lideres) {
        // Uno que ya se leyó no es repetido, aunque tenga otro igual antes: sus registros sí están.
        return jdbc.sql("""
                select d.lider_id, l.nombre as lider, d.entregado_el, d.nombre,
                       original.entregado_el as original_el, original.nombre as original_nombre,
                       (select count(*) from apoyo a
                        where a.campana_id = d.campana_id and a.documento_id = original.id) as registros
                from documento d
                join lider l on l.id = d.lider_id
                join lateral (
                    select anterior.* from documento anterior
                    where anterior.retirado_en is null
                      and anterior.campana_id = d.campana_id and anterior.lider_id = d.lider_id
                      and anterior.huella = d.huella
                      and (anterior.creado_en, anterior.id) < (d.creado_en, d.id)
                    order by anterior.creado_en, anterior.id
                    limit 1
                ) original on true
                where d.campana_id = :campanaId and d.lider_id in (:lideres)
                  and d.retirado_en is null and d.leido_en is null
                order by d.entregado_el, l.nombre, d.creado_en, d.id
                """)
                .param("campanaId", campanaId)
                .param("lideres", lideres)
                .query((fila, numero) -> new ArchivoRepetido(
                        fila.getObject("lider_id", UUID.class),
                        fila.getString("lider"),
                        new Procedencia(fila.getObject("entregado_el", LocalDate.class), fila.getString("nombre"), null, null),
                        new Procedencia(fila.getObject("original_el", LocalDate.class),
                                fila.getString("original_nombre"), null, null),
                        fila.getLong("registros")))
                .list();
    }

    @Override
    public List<Documento> delMismoListado(Documento documento) {
        return jdbc.sql("""
                select * from documento
                where listado_id = :listadoId and campana_id <> :campanaId and retirado_en is null
                order by creado_en, id
                """)
                .param("listadoId", documento.listadoId())
                .param("campanaId", documento.campanaId())
                .query(DocumentosPostgres::leerFicha)
                .list();
    }

    private DocumentoConsultado leer(ResultSet fila, int numero) throws SQLException {
        return new DocumentoConsultado(
                leerFicha(fila, numero), fila.getString("entregado_por"),
                fila.getObject("ya_entregado_el", LocalDate.class), fila.getLong("registros"));
    }

    private static Documento leerFicha(ResultSet fila, int numero) throws SQLException {
        return new Documento(
                fila.getObject("id", UUID.class),
                fila.getObject("campana_id", UUID.class),
                fila.getObject("listado_id", UUID.class),
                fila.getObject("lider_id", UUID.class),
                fila.getObject("entregado_el", LocalDate.class),
                fila.getString("recibido_por"),
                fila.getString("nombre"),
                TipoDocumento.valueOf(fila.getString("tipo")),
                fila.getLong("tamano"),
                fila.getString("huella"),
                Fechas.leer(fila, "creado_en"),
                Fechas.leer(fila, "leido_en"),
                Fechas.leer(fila, "retirado_en"),
                fila.getString("motivo_retiro"));
    }
}
