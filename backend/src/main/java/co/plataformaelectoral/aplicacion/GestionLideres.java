package co.plataformaelectoral.aplicacion;

import java.time.Clock;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import co.plataformaelectoral.aplicacion.puertos.Lideres;
import co.plataformaelectoral.dominio.Lider;
import co.plataformaelectoral.dominio.ReglaIncumplida;

@Service
@Transactional
public class GestionLideres {

    private final GestionCampanas campanas;
    private final Lideres lideres;
    private final Clock reloj;

    public GestionLideres(GestionCampanas campanas, Lideres lideres, Clock reloj) {
        this.campanas = campanas;
        this.lideres = lideres;
        this.reloj = reloj;
    }

    /** @param liderPadreId el líder al que pertenece, o {@code null} si no es sublíder */
    public Lider crear(UUID campanaId, String nombre, UUID liderPadreId) {
        campanas.exigirActiva(campanaId);
        Lider lider = liderPadreId == null
                ? Lider.nuevo(campanaId, nombre, reloj.instant())
                : buscar(campanaId, liderPadreId).nuevoSublider(nombre, reloj.instant());
        lideres.guardar(lider);
        return lider;
    }

    public Lider anotarCedula(UUID campanaId, UUID id, String cedula) {
        campanas.exigirActiva(campanaId);
        Lider lider = buscar(campanaId, id).conCedula(cedula);
        lideres.actualizarCedula(lider);
        return lider;
    }

    /** Solo para quien administra la plataforma. */
    @Transactional(readOnly = true)
    public List<LiderEnDosCampanas> enDosCampanas() {
        return lideres.enDosCampanas();
    }

    @Transactional(readOnly = true)
    public List<Lider> listar(UUID campanaId) {
        campanas.exigirQueExista(campanaId);
        return lideres.listar(campanaId);
    }

    /** Todos los que trabajan para un líder, directamente o a través de otros. */
    static List<Lider> losDeAbajo(Lider lider, List<Lider> todos) {
        List<Lider> encontrados = new ArrayList<>(List.of(lider));
        for (int i = 0; i < encontrados.size(); i++) {
            UUID padre = encontrados.get(i).id();
            todos.stream().filter(l -> padre.equals(l.liderPadreId())).forEach(encontrados::add);
        }
        return encontrados.subList(1, encontrados.size());
    }

    Lider buscar(UUID campanaId, UUID id) {
        return lideres.buscar(campanaId, id)
                .orElseThrow(() -> ReglaIncumplida.noEncontrado("No existe ese líder en esta campaña."));
    }
}
