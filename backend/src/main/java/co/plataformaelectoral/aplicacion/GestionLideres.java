package co.plataformaelectoral.aplicacion;

import java.time.Clock;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import java.util.stream.Collectors;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import co.plataformaelectoral.aplicacion.puertos.Lideres;
import co.plataformaelectoral.dominio.DatosLider;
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

    /**
     * Quien recibe un listado busca primero aquí, para no inscribir como nuevo a alguien que ya estaba.
     *
     * @param campanaId {@code null} para buscar en todas; eso es solo para quien administra
     */
    @Transactional(readOnly = true)
    public List<LiderEncontrado> buscarEnElDirectorio(UUID campanaId, String cedula, String celular, String nombre) {
        if (campanaId != null) {
            campanas.exigirQueExista(campanaId);
        }
        DatosLider datos = DatosLider.de(cedula, celular, nombre);
        if (datos.vacio()) {
            throw ReglaIncumplida.datoInvalido("Escribe la cédula, el celular o el nombre de quien buscas.");
        }
        return lideres.buscarEnElDirectorio(campanaId, datos.cedula(), datos.celular(), datos.nombre());
    }

    /**
     * @param esOtraPersona ya se miró el directorio, y no es ninguno de los que se parecen. Sin eso, si alguien de la
     *                      campaña se parece, no se crea
     */
    public Lider inscribir(
            UUID campanaId, String nombre, UUID liderPadreId, String cedula, String celular, String apodo,
            boolean esOtraPersona) {
        campanas.exigirActiva(campanaId);
        List<LiderEncontrado> parecidos = parecidos(campanaId, cedula, celular, nombre);
        if (!parecidos.isEmpty() && !esOtraPersona) {
            throw ReglaIncumplida.conflicto("Puede que ya esté inscrito: " + quienes(parecidos)
                    + ". Si es la misma persona, usa el que ya está; si es otra, confírmalo.");
        }
        Lider lider = crear(campanaId, nombre, liderPadreId).conCedula(cedula).conContacto(celular, apodo);
        exigirCedulaLibre(lider);
        lideres.actualizarDatos(lider);
        return lider;
    }

    /** Los de la campaña que podrían ser esa persona. Con otra cédula no lo son, aunque se llamen igual. */
    List<LiderEncontrado> parecidos(UUID campanaId, String cedula, String celular, String nombre) {
        DatosLider datos = DatosLider.de(cedula, celular, nombre);
        if (datos.vacio()) {
            return List.of();
        }
        return lideres.buscarEnElDirectorio(campanaId, datos.cedula(), datos.celular(), datos.nombre()).stream()
                .filter(encontrado -> !encontrado.otraCedula()).toList();
    }

    static String quienes(List<LiderEncontrado> encontrados) {
        return encontrados.stream()
                .map(e -> e.lider().nombre() + " (" + e.lider().codigo()
                        + (e.trabajaPara() == null ? "" : ", trabaja para " + e.trabajaPara()) + ")")
                .collect(Collectors.joining(", "));
    }

    private void exigirCedulaLibre(Lider lider) {
        if (lider.cedula() == null) {
            return;
        }
        lideres.listar(lider.campanaId()).stream()
                .filter(otro -> !otro.id().equals(lider.id()) && lider.cedula().equals(otro.cedula()))
                .findFirst()
                .ifPresent(otro -> {
                    throw ReglaIncumplida.conflicto("Esa cédula ya es de " + otro.nombre() + " (" + otro.codigo()
                            + ") en esta campaña. Si es la misma persona, usa el que ya está.");
                });
    }

    /** @param liderPadreId el líder al que pertenece, o {@code null} si no es sublíder */
    Lider crear(UUID campanaId, String nombre, UUID liderPadreId) {
        campanas.exigirActiva(campanaId);
        Lider lider = liderPadreId == null
                ? Lider.nuevo(campanaId, nombre, lideres.siguienteCodigo(), reloj.instant())
                : buscar(campanaId, liderPadreId).nuevoSublider(nombre, lideres.siguienteCodigo(), reloj.instant());
        lideres.guardar(lider);
        return lider;
    }

    /** La misma persona, con su código, en otra campaña donde todavía no está. */
    Lider inscribirDeOtraCampana(Lider lider, UUID campanaId, UUID liderPadreId, Instant ahora) {
        Lider alla = lider.para(campanaId, liderPadreId, lideres.siguienteCodigo(), ahora);
        exigirCedulaLibre(alla);
        lideres.guardar(alla);
        return alla;
    }

    /** Vacío o {@code null} borra el dato. */
    public Lider anotarContacto(UUID campanaId, UUID id, String celular, String apodo) {
        campanas.exigirActiva(campanaId);
        Lider lider = buscar(campanaId, id).conContacto(celular, apodo);
        lideres.actualizarDatos(lider);
        return lider;
    }

    public Lider anotarCedula(UUID campanaId, UUID id, String cedula) {
        campanas.exigirActiva(campanaId);
        Lider lider = buscar(campanaId, id).conCedula(cedula);
        exigirCedulaLibre(lider);
        lideres.actualizarDatos(lider);
        return lider;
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
