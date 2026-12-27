package co.plataformaelectoral.aplicacion;

import java.time.Clock;
import java.time.LocalDate;
import java.util.List;
import java.util.UUID;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import co.plataformaelectoral.aplicacion.puertos.Almacen;
import co.plataformaelectoral.aplicacion.puertos.Apoyos;
import co.plataformaelectoral.aplicacion.puertos.Consultas;
import co.plataformaelectoral.aplicacion.puertos.Documentos;
import co.plataformaelectoral.dominio.Documento;
import co.plataformaelectoral.dominio.Lider;
import co.plataformaelectoral.dominio.ReglaIncumplida;

@Service
@Transactional
public class GestionDocumentos {

    private final GestionCampanas campanas;
    private final GestionLideres lideres;
    private final Documentos documentos;
    private final Apoyos apoyos;
    private final Consultas consultas;
    private final Almacen almacen;
    private final Clock reloj;

    public GestionDocumentos(
            GestionCampanas campanas, GestionLideres lideres, Documentos documentos, Apoyos apoyos, Consultas consultas,
            Almacen almacen, Clock reloj) {
        this.campanas = campanas;
        this.lideres = lideres;
        this.documentos = documentos;
        this.apoyos = apoyos;
        this.consultas = consultas;
        this.almacen = almacen;
        this.reloj = reloj;
    }

    public DocumentoConsultado recibir(
            UUID campanaId, UUID liderId, String nombre, byte[] contenido, LocalDate entregadoEl, String recibidoPor) {
        campanas.exigirActiva(campanaId);
        Lider lider = lideres.buscar(campanaId, liderId);
        Documento documento = Documento.nuevo(lider, nombre, contenido, entregadoEl, recibidoPor, reloj.instant());
        documentos.guardar(documento);
        // Va de último: si falla, la ficha tampoco queda, y no hay documentos anotados sin su archivo.
        almacen.guardar(campanaId, documento.huella(), contenido);
        return consultar(campanaId, documento.id());
    }

    /** Si ya se había leído, sus registros dejan de contar y cada uno dice por qué. */
    public DocumentoConsultado retirar(UUID campanaId, UUID id, String motivo) {
        campanas.exigirActiva(campanaId);
        Documento retirado = consultar(campanaId, id).documento().retirar(motivo, reloj.instant());
        documentos.guardarRetiro(retirado);
        apoyos.descartarLosDelDocumento(
                campanaId, id, "se retiró el documento (" + retirado.motivoRetiro() + ")", retirado.retiradoEn());
        consultas.borrarSinApoyo(campanaId);
        return consultar(campanaId, id);
    }

    @Transactional(readOnly = true)
    public List<DocumentoConsultado> listar(UUID campanaId, UUID liderId, int pagina, int tamano) {
        campanas.exigirQueExista(campanaId);
        if (liderId != null) {
            lideres.buscar(campanaId, liderId);
        }
        return documentos.listar(campanaId, liderId, pagina, tamano);
    }

    @Transactional(readOnly = true)
    public Archivo abrir(UUID campanaId, UUID id) {
        Documento documento = consultar(campanaId, id).documento();
        return new Archivo(documento, almacen.leer(campanaId, documento.huella()));
    }

    public record Archivo(Documento documento, byte[] contenido) {
    }

    DocumentoConsultado consultar(UUID campanaId, UUID id) {
        return documentos.buscar(campanaId, id)
                .orElseThrow(() -> ReglaIncumplida.noEncontrado("No existe ese documento en esta campaña."));
    }
}
