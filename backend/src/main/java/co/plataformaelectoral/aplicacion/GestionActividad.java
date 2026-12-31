package co.plataformaelectoral.aplicacion;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import co.plataformaelectoral.aplicacion.puertos.Actividades;
import co.plataformaelectoral.dominio.Usuario;

/** El libro de quién hizo qué. */
@Service
@Transactional
public class GestionActividad {

    private final Actividades actividades;

    public GestionActividad(Actividades actividades) {
        this.actividades = actividades;
    }

    public void anotar(Usuario quien, Actividad actividad) {
        actividades.anotar(quien.id(), actividad);
    }
}
