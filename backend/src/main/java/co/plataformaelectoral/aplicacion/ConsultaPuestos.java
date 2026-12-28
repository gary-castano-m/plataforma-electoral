package co.plataformaelectoral.aplicacion;

import java.util.List;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import co.plataformaelectoral.aplicacion.puertos.Puestos;
import co.plataformaelectoral.dominio.PuestoVotacion;

@Service
@Transactional(readOnly = true)
public class ConsultaPuestos {

    private final Puestos puestos;

    public ConsultaPuestos(Puestos puestos) {
        this.puestos = puestos;
    }

    public Lista buscar(String municipio, String nombre) {
        return new Lista(puestos.eleccionVigente(), puestos.buscar(municipio, nombre));
    }

    /** La lista siempre dice de qué elección es: los puestos cambian de una a otra. */
    public record Lista(String eleccion, List<PuestoVotacion> puestos) {
    }
}
