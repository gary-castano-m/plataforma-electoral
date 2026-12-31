package co.plataformaelectoral.aplicacion;

import java.time.Clock;
import java.util.List;
import java.util.UUID;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import co.plataformaelectoral.aplicacion.puertos.Campanas;
import co.plataformaelectoral.aplicacion.puertos.Partidos;
import co.plataformaelectoral.dominio.Campana;
import co.plataformaelectoral.dominio.EstadoCampana;
import co.plataformaelectoral.dominio.Ficha;
import co.plataformaelectoral.dominio.Partido;
import co.plataformaelectoral.dominio.ReglaIncumplida;
import co.plataformaelectoral.dominio.Territorio;
import co.plataformaelectoral.dominio.Usuario;

@Service
@Transactional
public class GestionCampanas {

    private final Campanas campanas;
    private final Partidos partidos;
    private final Clock reloj;

    public GestionCampanas(Campanas campanas, Partidos partidos, Clock reloj) {
        this.campanas = campanas;
        this.partidos = partidos;
        this.reloj = reloj;
    }

    public Campana crear(String nombre) {
        Campana campana = Campana.nueva(nombre, reloj.instant());
        campanas.guardar(campana);
        return campana;
    }

    public Campana crear(Ficha ficha) {
        Campana campana = Campana.nueva(ficha, reloj.instant());
        campanas.guardar(campana);
        campanas.actualizarFicha(campana);
        return campana;
    }

    public Campana cambiarFicha(UUID id, Ficha ficha) {
        Campana campana = campanas.buscarParaCambiarEstado(id).orElseThrow(GestionCampanas::noExiste).con(ficha);
        campanas.actualizarFicha(campana);
        return campana;
    }

    @Transactional(readOnly = true)
    public List<Partido> partidos() {
        return partidos.vigentes();
    }

    @Transactional(readOnly = true)
    public Partido partido(String codigo) {
        return partidos.buscar(codigo).orElseThrow(() -> ReglaIncumplida.datoInvalido("No existe ese partido."));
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
        campanas.actualizarFicha(campana);
        return campana;
    }

    @Transactional(readOnly = true)
    public List<Campana> listar() {
        return campanas.listar();
    }

    /** Solo las suyas: que existan otras campañas tampoco se le cuenta. */
    @Transactional(readOnly = true)
    public List<Campana> listarPara(Usuario usuario) {
        return campanas.listar().stream().filter(campana -> usuario.alcanza(campana.id())).toList();
    }

    /** Para consultar: sirve en cualquier estado. */
    void exigirQueExista(UUID id) {
        buscar(id);
    }

    Campana buscar(UUID id) {
        return campanas.buscar(id).orElseThrow(GestionCampanas::noExiste);
    }

    /** Para escribir: además tiene que estar activa. */
    void exigirActiva(UUID id) {
        campanas.buscarParaEscribirEnElla(id).orElseThrow(GestionCampanas::noExiste).exigirActiva();
    }

    boolean estaActiva(UUID id) {
        return campanas.buscarParaEscribirEnElla(id).filter(c -> c.estado() == EstadoCampana.ACTIVA).isPresent();
    }

    boolean leFaltaTerritorio(UUID id) {
        return campanas.buscar(id).orElseThrow(GestionCampanas::noExiste).territorio() == null;
    }

    boolean compiten(UUID unaId, UUID otraId) {
        return campanas.compiten(unaId, otraId);
    }

    void exigirTerritorio(UUID id) {
        campanas.buscar(id).orElseThrow(GestionCampanas::noExiste).exigirTerritorio();
    }

    private static ReglaIncumplida noExiste() {
        return ReglaIncumplida.noEncontrado("No existe esa campaña.");
    }
}
