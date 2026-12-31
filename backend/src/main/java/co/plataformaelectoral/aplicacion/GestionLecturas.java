package co.plataformaelectoral.aplicacion;

import java.text.Normalizer;
import java.time.Clock;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.ArrayList;
import java.util.EnumMap;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.TreeSet;
import java.util.UUID;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import co.plataformaelectoral.aplicacion.puertos.Apoyos;
import co.plataformaelectoral.aplicacion.puertos.Documentos;
import co.plataformaelectoral.dominio.Apoyo;
import co.plataformaelectoral.dominio.Documento;
import co.plataformaelectoral.dominio.EstadoApoyo;
import co.plataformaelectoral.dominio.Lider;
import co.plataformaelectoral.dominio.ReglaIncumplida;
import co.plataformaelectoral.dominio.RenglonLeido;

/** Convierte lo que se leyó de un documento en apoyos. Se guarda todo o nada. */
@Service
@Transactional
public class GestionLecturas {

    private final GestionCampanas campanas;
    private final GestionLideres lideres;
    private final GestionDocumentos gestionDocumentos;
    private final GestionReparto reparto;
    private final Documentos documentos;
    private final Apoyos apoyos;
    private final Clock reloj;

    public GestionLecturas(
            GestionCampanas campanas, GestionLideres lideres, GestionDocumentos gestionDocumentos,
            GestionReparto reparto, Documentos documentos, Apoyos apoyos, Clock reloj) {
        this.campanas = campanas;
        this.lideres = lideres;
        this.gestionDocumentos = gestionDocumentos;
        this.reparto = reparto;
        this.documentos = documentos;
        this.apoyos = apoyos;
        this.reloj = reloj;
    }

    /**
     * @param crearSublideres si se crean los que vienen en las hojas y no existen. Si no, se rechaza la lectura y se
     *                        dice cuáles faltan: un nombre mal leído no debe aparecer como un sublíder nuevo sin aviso
     */
    public LecturaRegistrada registrar(
            UUID campanaId, UUID documentoId, List<RenglonLeido> renglones, boolean crearSublideres) {
        campanas.exigirActiva(campanaId);
        DocumentoConsultado consultado = gestionDocumentos.consultar(campanaId, documentoId);
        if (consultado.estado() == DocumentoConsultado.Estado.REPETIDO) {
            throw ReglaIncumplida.conflicto(consultado.explicacion());
        }
        Instant ahora = reloj.instant().truncatedTo(ChronoUnit.MICROS);
        Documento documento = consultado.documento().marcarLeido(ahora);
        documentos.guardarLectura(documento);

        List<String> creados = new ArrayList<>();
        Map<String, Lider> porNombre = quienesRecogieron(documento, renglones, crearSublideres, creados);
        Map<EstadoApoyo, Long> cuantos = new EnumMap<>(EstadoApoyo.class);
        for (int i = 0; i < renglones.size(); i++) {
            RenglonLeido renglon = renglones.get(i);
            // Un microsegundo de diferencia entre uno y otro: así el listado sale en el orden de la hoja.
            Apoyo apoyo = Apoyo.leido(
                    porNombre.get(comparable(renglon.sublider())), documento, renglon, ahora.plus(i, ChronoUnit.MICROS));
            apoyos.guardar(apoyo);
            cuantos.merge(apoyo.estado(), 1L, Long::sum);
        }
        reparto.repartirLectura(documento);
        return new LecturaRegistrada(
                gestionDocumentos.consultar(campanaId, documentoId),
                cuantos.getOrDefault(EstadoApoyo.CONFIRMADO, 0L),
                cuantos.getOrDefault(EstadoApoyo.POR_REVISAR, 0L),
                cuantos.getOrDefault(EstadoApoyo.MAL_ESCRITA, 0L),
                cuantos.getOrDefault(EstadoApoyo.DESCARTADO, 0L),
                creados);
    }

    /** El dueño del documento y los sublíderes que se nombran en sus hojas, por nombre. Sin nombre es el dueño. */
    private Map<String, Lider> quienesRecogieron(
            Documento documento, List<RenglonLeido> renglones, boolean crear, List<String> creados) {
        List<Lider> todos = lideres.listar(documento.campanaId());
        Lider dueno = lideres.buscar(documento.campanaId(), documento.liderId());
        Map<String, Lider> porNombre = new HashMap<>(Map.of("", dueno, comparable(dueno.nombre()), dueno));
        TreeSet<String> faltan = new TreeSet<>();
        for (RenglonLeido renglon : renglones) {
            String nombre = comparable(renglon.sublider());
            if (porNombre.containsKey(nombre)) {
                continue;
            }
            List<Lider> encontrados = GestionLideres.losDeAbajo(dueno, todos).stream()
                    .filter(lider -> comparable(lider.nombre()).equals(nombre))
                    .toList();
            if (encontrados.size() > 1) {
                throw ReglaIncumplida.conflicto(dueno.nombre() + " tiene más de un sublíder llamado "
                        + encontrados.getFirst().nombre() + ". Cámbiale el nombre a uno para poder distinguirlos.");
            }
            if (!encontrados.isEmpty()) {
                porNombre.put(nombre, encontrados.getFirst());
            } else if (crear) {
                List<LiderEncontrado> parecidos = lideres.parecidos(documento.campanaId(), null, null, renglon.sublider());
                if (!parecidos.isEmpty()) {
                    throw ReglaIncumplida.conflicto("Puede que " + renglon.sublider().strip() + " ya esté inscrito: "
                            + GestionLideres.quienes(parecidos) + ". Si es la misma persona, usa el que ya está; si es "
                            + "otra, créala primero como sublíder de " + dueno.nombre() + " y vuelve a enviar la lectura.");
                }
                Lider nuevo = lideres.crear(documento.campanaId(), renglon.sublider(), dueno.id());
                porNombre.put(nombre, nuevo);
                creados.add(nuevo.nombre());
            } else {
                faltan.add(renglon.sublider().strip());
            }
        }
        if (!faltan.isEmpty()) {
            throw ReglaIncumplida.conflicto("Estas personas no son sublíderes de " + dueno.nombre() + ": "
                    + String.join(", ", faltan) + ". Revisa que el nombre esté bien leído o pide crearlos.");
        }
        return porNombre;
    }

    /** "  JOSÉ  Prueba" y "Jose Prueba" son la misma persona. */
    private static String comparable(String nombre) {
        if (nombre == null) {
            return "";
        }
        return Normalizer.normalize(nombre, Normalizer.Form.NFD)
                .replaceAll("\\p{M}", "").strip().replaceAll("\\s+", " ").toLowerCase(Locale.ROOT);
    }
}
