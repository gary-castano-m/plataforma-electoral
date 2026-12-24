package co.plataformaelectoral.aplicacion;

import java.time.Clock;
import java.util.List;
import java.util.UUID;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import co.plataformaelectoral.aplicacion.puertos.Grupos;
import co.plataformaelectoral.aplicacion.puertos.Lideres;
import co.plataformaelectoral.dominio.Grupo;
import co.plataformaelectoral.dominio.Lider;
import co.plataformaelectoral.dominio.ReglaIncumplida;

@Service
@Transactional
public class GestionGrupos {

    private final GestionCampanas campanas;
    private final GestionLideres gestionLideres;
    private final Grupos grupos;
    private final Lideres lideres;
    private final Clock reloj;

    public GestionGrupos(
            GestionCampanas campanas, GestionLideres gestionLideres, Grupos grupos, Lideres lideres, Clock reloj) {
        this.campanas = campanas;
        this.gestionLideres = gestionLideres;
        this.grupos = grupos;
        this.lideres = lideres;
        this.reloj = reloj;
    }

    public Grupo crear(UUID campanaId, String nombre) {
        campanas.exigirActiva(campanaId);
        Grupo grupo = Grupo.nuevo(campanaId, nombre, reloj.instant());
        grupos.guardar(grupo);
        return grupo;
    }

    /** @param grupoId {@code null} para sacar al líder del grupo en el que esté */
    public Lider ubicarLider(UUID campanaId, UUID liderId, UUID grupoId) {
        campanas.exigirActiva(campanaId);
        Grupo grupo = grupoId == null ? null : buscar(campanaId, grupoId);
        Lider lider = gestionLideres.buscar(campanaId, liderId).enGrupo(grupo);
        lideres.actualizarGrupo(lider);
        return lider;
    }

    @Transactional(readOnly = true)
    public List<Grupo> listar(UUID campanaId) {
        campanas.exigirQueExista(campanaId);
        return grupos.listar(campanaId);
    }

    Grupo buscar(UUID campanaId, UUID id) {
        return grupos.buscar(campanaId, id)
                .orElseThrow(() -> ReglaIncumplida.noEncontrado("No existe ese grupo en esta campaña."));
    }
}
