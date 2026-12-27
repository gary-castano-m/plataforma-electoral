package co.plataformaelectoral.aplicacion.puertos;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

import co.plataformaelectoral.aplicacion.LiderEnCampana;
import co.plataformaelectoral.aplicacion.PosibleMismoLider;
import co.plataformaelectoral.dominio.CodigoLider;
import co.plataformaelectoral.dominio.Lider;

/** Puerto de salida. Mira a los líderes de todas las campañas, y por eso es solo para quien administra. */
public interface Identidades {

    /** @param liderId {@code null} para las de todos */
    List<PosibleMismoLider> porAclarar(UUID liderId);

    Optional<Lider> buscar(UUID liderId);

    /** Los lugares que ocupa esa persona, uno por campaña. */
    List<LiderEnCampana> conCodigo(CodigoLider codigo);

    void cambiarCodigo(Lider lider);

    void anotarDistintos(UUID unLiderId, UUID otroLiderId);

    void olvidarDistintos(UUID unLiderId, UUID otroLiderId);
}
