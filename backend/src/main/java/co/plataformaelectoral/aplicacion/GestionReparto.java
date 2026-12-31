package co.plataformaelectoral.aplicacion;

import java.time.Clock;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import java.util.function.Function;
import java.util.stream.Collectors;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import co.plataformaelectoral.aplicacion.puertos.Almacen;
import co.plataformaelectoral.aplicacion.puertos.Apoyos;
import co.plataformaelectoral.aplicacion.puertos.Consultas;
import co.plataformaelectoral.aplicacion.puertos.Documentos;
import co.plataformaelectoral.aplicacion.puertos.Lideres;
import co.plataformaelectoral.dominio.Apoyo;
import co.plataformaelectoral.dominio.Campana;
import co.plataformaelectoral.dominio.CodigoLider;
import co.plataformaelectoral.dominio.Documento;
import co.plataformaelectoral.dominio.EstadoCampana;
import co.plataformaelectoral.dominio.Lider;
import co.plataformaelectoral.dominio.ReglaIncumplida;
import co.plataformaelectoral.dominio.Usuario;

/**
 * Un listado que sirve a varios candidatos que no compiten: el líder trae gente de los pueblos, para la gobernación, y de
 * una localidad, para edil. Se sube y se lee una vez.
 *
 * <p>Cada campaña recibe su propia copia, con su propio líder y sus propios registros. Así cada una descuenta según su
 * territorio, y nada de lo que se ve en una dice que el listado también está en otra.
 */
@Service
@Transactional
public class GestionReparto {

    private final GestionCampanas campanas;
    private final GestionLideres gestionLideres;
    private final GestionDocumentos gestionDocumentos;
    private final Lideres lideres;
    private final Documentos documentos;
    private final Apoyos apoyos;
    private final Consultas consultas;
    private final Almacen almacen;
    private final Clock reloj;

    public GestionReparto(
            GestionCampanas campanas, GestionLideres gestionLideres, GestionDocumentos gestionDocumentos, Lideres lideres,
            Documentos documentos, Apoyos apoyos, Consultas consultas, Almacen almacen, Clock reloj) {
        this.campanas = campanas;
        this.gestionLideres = gestionLideres;
        this.gestionDocumentos = gestionDocumentos;
        this.lideres = lideres;
        this.documentos = documentos;
        this.apoyos = apoyos;
        this.consultas = consultas;
        this.almacen = almacen;
        this.reloj = reloj;
    }

    /** Las otras campañas activas de esta persona. Las que no son suyas no se nombran. */
    @Transactional(readOnly = true)
    public List<CampanaParaAsignar> opciones(UUID campanaId, UUID documentoId, Usuario quien) {
        DocumentoConsultado consultado = gestionDocumentos.consultar(campanaId, documentoId);
        Map<UUID, Documento> asignados = asignados(consultado.documento());
        return campanas.listarPara(quien).stream()
                .filter(campana -> !campana.id().equals(campanaId))
                .filter(campana -> asignados.containsKey(campana.id()) || campana.estado() == EstadoCampana.ACTIVA)
                .map(campana -> opcion(consultado, asignados, campana, quien))
                .toList();
    }

    private CampanaParaAsignar opcion(
            DocumentoConsultado consultado, Map<UUID, Documento> asignados, Campana campana, Usuario quien) {
        Documento alla = asignados.get(campana.id());
        if (alla != null) {
            return faltanRegistros(consultado.documento(), alla)
                    ? new CampanaParaAsignar(campana.id(), campana.nombre(), CampanaParaAsignar.Estado.FALTAN_REGISTROS,
                            "Tiene el documento, pero faltan sus registros. Asígnalo otra vez para pasarlos.")
                    : new CampanaParaAsignar(campana.id(), campana.nombre(), CampanaParaAsignar.Estado.ASIGNADO,
                            "Ya lo tiene.");
        }
        return porQueNo(consultado, asignados, campana, quien)
                .map(porQue -> new CampanaParaAsignar(
                        campana.id(), campana.nombre(), CampanaParaAsignar.Estado.NO_SE_PUEDE, porQue))
                .orElseGet(() -> new CampanaParaAsignar(
                        campana.id(), campana.nombre(), CampanaParaAsignar.Estado.SE_PUEDE, null));
    }

    /**
     * @param autorizado    quien lo asigna confirma que esas personas también autorizaron a ese candidato
     * @param esOtraPersona ya se miró que los líderes de este listado no son los que se les parecen en la otra campaña
     */
    public void asignar(
            UUID campanaId, UUID documentoId, UUID destinoId, boolean autorizado, boolean esOtraPersona, Usuario quien) {
        Campana destino = campanas.listarPara(quien).stream()
                .filter(campana -> campana.id().equals(destinoId) && !destinoId.equals(campanaId))
                .findFirst()
                .orElseThrow(() -> ReglaIncumplida.noEncontrado("No existe esa campaña."));
        campanas.exigirActiva(campanaId);
        campanas.exigirActiva(destinoId);
        DocumentoConsultado consultado = gestionDocumentos.consultar(campanaId, documentoId);
        Documento documento = consultado.documento();
        Map<UUID, Documento> asignados = asignados(documento);
        Documento alla = asignados.get(destinoId);
        if (alla != null && !faltanRegistros(documento, alla)) {
            throw ReglaIncumplida.conflicto("Esa campaña ya tiene este listado.");
        }
        if (alla == null) {
            porQueNo(consultado, asignados, destino, quien).ifPresent(porQue -> {
                throw ReglaIncumplida.conflicto(porQue);
            });
        }
        if (!autorizado) {
            throw ReglaIncumplida.datoInvalido(
                    "Antes de asignarlo, confirma que la autorización de estas personas también cubre a ese candidato.");
        }
        List<Apoyo> leidos = documento.leidoEn() == null ? List.of() : apoyos.delDocumento(campanaId, documentoId);
        Mudanza mudanza = new Mudanza(campanaId, destinoId, documento, leidos);
        if (!esOtraPersona && !mudanza.parecidos().isEmpty()) {
            throw ReglaIncumplida.conflicto("Puede que en " + destino.nombre() + " ya estén inscritos: "
                    + GestionLideres.quienes(mudanza.parecidos()) + ". Si son otras personas, confírmalo. Si son las mismas, "
                    + "primero hay que unir sus fichas: el administrador lo hace en la entrada, donde se pregunta quiénes "
                    + "son la misma persona.");
        }
        Instant ahora = ahora();
        if (alla == null) {
            alla = documento.para(mudanza.enDestino(documento.liderId(), ahora), ahora);
            documentos.guardar(alla);
            almacen.guardar(destinoId, alla.huella(), almacen.leer(campanaId, documento.huella()));
            if (gestionDocumentos.consultar(destinoId, alla.id()).estado() == DocumentoConsultado.Estado.REPETIDO) {
                throw ReglaIncumplida.conflicto("En " + destino.nombre() + " ya está este mismo archivo, subido aparte.");
            }
        }
        if (documento.leidoEn() != null) {
            pasarRegistros(mudanza, alla, ahora);
        }
    }

    /**
     * Al leer un documento, sus registros pasan también a las campañas a las que ya se había asignado. Si en alguna no se
     * puede sin preguntar, allá queda por leer: detener esta lectura contaría que esa campaña existe.
     */
    void repartirLectura(Documento leido) {
        List<Apoyo> registros = apoyos.delDocumento(leido.campanaId(), leido.id());
        for (Documento alla : documentos.delMismoListado(leido)) {
            if (alla.leidoEn() != null || !campanas.estaActiva(alla.campanaId())
                    || gestionDocumentos.consultar(alla.campanaId(), alla.id()).estado() != DocumentoConsultado.Estado.POR_LEER) {
                continue;
            }
            Mudanza mudanza = new Mudanza(leido.campanaId(), alla.campanaId(), leido, registros);
            if (mudanza.parecidos().isEmpty()) {
                pasarRegistros(mudanza, alla, ahora());
            }
        }
    }

    private void pasarRegistros(Mudanza mudanza, Documento alla, Instant ahora) {
        documentos.guardarLectura(alla.marcarLeido(ahora));
        for (int i = 0; i < mudanza.registros.size(); i++) {
            Apoyo apoyo = mudanza.registros.get(i);
            // Un microsegundo entre uno y otro, para conservar el orden de la hoja.
            apoyos.guardar(apoyo.para(
                    mudanza.enDestino(apoyo.liderId(), ahora), alla, ahora.plus(i, ChronoUnit.MICROS)));
        }
        consultas.copiar(mudanza.origenId, alla.campanaId(), alla.id());
    }

    private Map<UUID, Documento> asignados(Documento documento) {
        return documentos.delMismoListado(documento).stream()
                .collect(Collectors.toMap(Documento::campanaId, Function.identity()));
    }

    private static boolean faltanRegistros(Documento aqui, Documento alla) {
        return aqui.leidoEn() != null && alla.leidoEn() == null;
    }

    private Optional<String> porQueNo(
            DocumentoConsultado consultado, Map<UUID, Documento> asignados, Campana destino, Usuario quien) {
        Documento documento = consultado.documento();
        switch (consultado.estado()) {
            case RETIRADO -> {
                return Optional.of("Este documento está retirado.");
            }
            case REPETIDO -> {
                return Optional.of("Es idéntico a uno anterior: asigna el primero.");
            }
            case POR_LEER, LEIDO -> {
            }
        }
        if (destino.territorio() == null) {
            return Optional.of("Primero di a qué cargo aspira: así se sabe si compite con otra.");
        }
        if (campanas.leFaltaTerritorio(documento.campanaId())) {
            return Optional.of("Primero di a qué cargo aspira esta campaña: así se sabe si las dos compiten.");
        }
        if (campanas.compiten(documento.campanaId(), destino.id())) {
            return Optional.of("Compite con esta campaña: es el mismo cargo en el mismo territorio.");
        }
        for (UUID otra : asignados.keySet()) {
            if (campanas.compiten(otra, destino.id())) {
                // Si no es de las suyas, ni siquiera se insinúa que hay otra.
                return Optional.of(quien.alcanza(otra)
                        ? "Compite con otra campaña que ya tiene este listado."
                        : "No se puede asignar a esta campaña. Pregúntale al administrador.");
            }
        }
        return Optional.empty();
    }

    private Instant ahora() {
        return reloj.instant().truncatedTo(ChronoUnit.MICROS);
    }

    /** Lo que hay que pasar de una campaña a otra, y quién es allá cada líder del listado. */
    private final class Mudanza {

        private final UUID origenId;
        private final UUID destinoId;
        private final List<Apoyo> registros;
        private final Map<UUID, Lider> deOrigen;
        private final Map<CodigoLider, Lider> deDestino = new HashMap<>();
        /** Los del listado que allá no están, y después de cada uno su líder si tampoco está. */
        private final Set<Lider> nuevos = new LinkedHashSet<>();

        Mudanza(UUID origenId, UUID destinoId, Documento documento, List<Apoyo> registros) {
            this.origenId = origenId;
            this.destinoId = destinoId;
            this.registros = registros;
            this.deOrigen = lideres.listar(origenId).stream().collect(Collectors.toMap(Lider::id, Function.identity()));
            lideres.listar(destinoId).forEach(lider -> deDestino.put(lider.codigo(), lider));
            Set<UUID> delListado = new LinkedHashSet<>(List.of(documento.liderId()));
            registros.forEach(apoyo -> delListado.add(apoyo.liderId()));
            for (UUID id : delListado) {
                for (Lider l = deOrigen.get(id); l != null && !deDestino.containsKey(l.codigo()); l = deOrigen.get(l.liderPadreId())) {
                    nuevos.add(l);
                }
            }
        }

        /** Los que ya estaban allá y se parecen a uno que habría que inscribir. */
        List<LiderEncontrado> parecidos() {
            List<LiderEncontrado> encontrados = new ArrayList<>();
            for (Lider nuevo : nuevos) {
                encontrados.addAll(gestionLideres.parecidos(
                        destinoId, nuevo.cedula() == null ? null : nuevo.cedula().numero(), nuevo.celular(), nuevo.nombre()));
            }
            return encontrados.stream().distinct().toList();
        }

        /** Si allá no está, lo inscribe debajo de su mismo líder. */
        Lider enDestino(UUID liderId, Instant ahora) {
            Lider aqui = deOrigen.get(liderId);
            Lider alla = deDestino.get(aqui.codigo());
            if (alla == null) {
                UUID padre = aqui.esSublider() ? enDestino(aqui.liderPadreId(), ahora).id() : null;
                alla = gestionLideres.inscribirDeOtraCampana(aqui, destinoId, padre, ahora);
                deDestino.put(alla.codigo(), alla);
            }
            return alla;
        }
    }
}
