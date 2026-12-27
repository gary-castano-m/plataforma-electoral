package co.plataformaelectoral.aplicacion;

import java.util.Comparator;
import java.util.List;
import java.util.UUID;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import co.plataformaelectoral.aplicacion.puertos.Identidades;
import co.plataformaelectoral.aplicacion.puertos.Lideres;
import co.plataformaelectoral.dominio.CodigoLider;
import co.plataformaelectoral.dominio.Lider;
import co.plataformaelectoral.dominio.ReglaIncumplida;

/** Quién es quién entre campañas. Solo para quien administra la plataforma. */
@Service
@Transactional
public class GestionIdentidades {

    private final Identidades identidades;
    private final Lideres lideres;

    public GestionIdentidades(Identidades identidades, Lideres lideres) {
        this.identidades = identidades;
        this.lideres = lideres;
    }

    /** @param liderId {@code null} para las de todos */
    @Transactional(readOnly = true)
    public List<PosibleMismoLider> porAclarar(UUID liderId) {
        return identidades.porAclarar(liderId);
    }

    @Transactional(readOnly = true)
    public List<LiderEnCampana> dondeEsta(CodigoLider codigo) {
        List<LiderEnCampana> lugares = identidades.conCodigo(codigo);
        if (lugares.isEmpty()) {
            throw ReglaIncumplida.noEncontrado("Nadie tiene el código " + codigo + ".");
        }
        return lugares;
    }

    /** Son la misma persona: quedan con el código más antiguo, ellos y los que ya estaban unidos a cualquiera. */
    public List<LiderEnCampana> unir(UUID unLiderId, UUID otroLiderId) {
        Lider uno = buscar(unLiderId);
        Lider otro = buscar(otroLiderId);
        if (!uno.codigo().equals(otro.codigo())) {
            boolean unoEsMasAntiguo = uno.codigo().numero() < otro.codigo().numero();
            List<LiderEnCampana> quedan = identidades.conCodigo(unoEsMasAntiguo ? uno.codigo() : otro.codigo());
            List<LiderEnCampana> cambian = identidades.conCodigo(unoEsMasAntiguo ? otro.codigo() : uno.codigo());
            for (LiderEnCampana queda : quedan) {
                for (LiderEnCampana cambia : cambian) {
                    exigirQuePuedanSerElMismo(queda, cambia);
                    identidades.olvidarDistintos(queda.lider().id(), cambia.lider().id());
                }
            }
            CodigoLider codigo = quedan.getFirst().lider().codigo();
            cambian.forEach(cambia -> identidades.cambiarCodigo(cambia.lider().conCodigo(codigo)));
        }
        return identidades.conCodigo(buscar(unLiderId).codigo());
    }

    /** Se parecen, pero son dos personas: no se vuelve a preguntar. */
    public void distinguir(UUID unLiderId, UUID otroLiderId) {
        if (buscar(unLiderId).codigo().equals(buscar(otroLiderId).codigo())) {
            throw ReglaIncumplida.conflicto("Están unidos como la misma persona. Para deshacerlo, separa a uno.");
        }
        identidades.anotarDistintos(unLiderId, otroLiderId);
    }

    /**
     * Lo habían unido por error: cada uno vuelve a su código, y no se vuelve a preguntar si es el mismo. Si el código
     * que comparten era el suyo, lo conserva, y los demás siguen juntos con el más antiguo de los que ellos tenían.
     */
    public Lider separar(UUID liderId) {
        Lider lider = buscar(liderId);
        List<LiderEnCampana> otros = identidades.conCodigo(lider.codigo()).stream()
                .filter(otro -> !otro.lider().id().equals(liderId)).toList();
        if (otros.isEmpty()) {
            throw ReglaIncumplida.conflicto(lider.nombre() + " no está unido a nadie.");
        }
        if (lider.codigo().equals(lider.codigoPropio())) {
            CodigoLider deLosDemas = otros.stream().map(otro -> otro.lider().codigoPropio())
                    .min(Comparator.comparingLong(CodigoLider::numero)).orElseThrow();
            CodigoLider codigo = siEstaLibre(deLosDemas);
            otros.forEach(otro -> identidades.cambiarCodigo(otro.lider().conCodigo(codigo)));
        } else {
            lider = lider.conCodigo(siEstaLibre(lider.codigoPropio()));
            identidades.cambiarCodigo(lider);
        }
        otros.forEach(otro -> identidades.anotarDistintos(liderId, otro.lider().id()));
        return lider;
    }

    /** Un código nunca pasa a otra persona: si alguien lo está usando, se da uno nuevo. */
    private CodigoLider siEstaLibre(CodigoLider codigo) {
        return identidades.conCodigo(codigo).isEmpty() ? codigo : lideres.siguienteCodigo();
    }

    private static void exigirQuePuedanSerElMismo(LiderEnCampana uno, LiderEnCampana otro) {
        if (uno.lider().campanaId().equals(otro.lider().campanaId())) {
            throw ReglaIncumplida.conflicto("No se pueden unir: " + uno.lider().nombre() + " y " + otro.lider().nombre()
                    + " están los dos en \"" + uno.campana() + "\".");
        }
        if (uno.lider().cedula() != null && otro.lider().cedula() != null
                && !uno.lider().cedula().equals(otro.lider().cedula())) {
            throw ReglaIncumplida.conflicto("No se pueden unir: tienen cédulas distintas. Si una está mal, corrígela primero.");
        }
    }

    private Lider buscar(UUID id) {
        return identidades.buscar(id).orElseThrow(() -> ReglaIncumplida.noEncontrado("No existe ese líder."));
    }
}
