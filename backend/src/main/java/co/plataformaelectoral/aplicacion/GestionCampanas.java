package co.plataformaelectoral.aplicacion;

import java.time.Clock;
import java.util.List;
import java.util.UUID;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import co.plataformaelectoral.aplicacion.puertos.Campanas;
import co.plataformaelectoral.dominio.Campana;
import co.plataformaelectoral.dominio.EstadoCampana;
import co.plataformaelectoral.dominio.ReglaIncumplida;
import co.plataformaelectoral.dominio.Territorio;

@Service
@Transactional
public class GestionCampanas {

    private final Campanas campanas;
    private final Clock reloj;

    public GestionCampanas(Campanas campanas, Clock reloj) {
        this.campanas = campanas;
        this.reloj = reloj;
    }

    public Campana crear(String nombre) {
        Campana campana = Campana.nueva(nombre, reloj.instant());
        campanas.guardar(campana);
        return campana;
    }

    public Campana cambiarEstado(UUID id, EstadoCampana estado) {
        Campana campana = campanas.buscarParaCambiarEstado(id)
                .orElseThrow(GestionCampanas::noExiste)
                .cambiarEstado(estado);
        campanas.actualizarEstado(campana);
        return campana;
    }

    public Campana definirTerritorio(UUID id, Territorio territorio) {
        Campana campana = campanas.buscarParaCambiarEstado(id)
                .orElseThrow(GestionCampanas::noExiste)
                .aspirarA(territorio);
        campanas.actualizarTerritorio(campana);
        return campana;
    }

    @Transactional(readOnly = true)
    public List<Campana> listar() {
        return campanas.listar();
    }

    /** Para consultar: sirve en cualquier estado. */
    void exigirQueExista(UUID id) {
        campanas.buscar(id).orElseThrow(GestionCampanas::noExiste);
    }

    /** Para escribir: además tiene que estar activa. */
    void exigirActiva(UUID id) {
        campanas.buscarParaEscribirEnElla(id).orElseThrow(GestionCampanas::noExiste).exigirActiva();
    }

    void exigirTerritorio(UUID id) {
        campanas.buscar(id).orElseThrow(GestionCampanas::noExiste).exigirTerritorio();
    }

    private static ReglaIncumplida noExiste() {
        return ReglaIncumplida.noEncontrado("No existe esa campaña.");
    }
}
