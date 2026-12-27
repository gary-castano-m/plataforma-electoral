package co.plataformaelectoral.dominio;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.nio.charset.StandardCharsets;
import java.time.Instant;
import java.time.LocalDate;
import java.util.Arrays;
import java.util.UUID;

import org.junit.jupiter.api.Test;

class DocumentoTest {

    private static final byte[] PDF = "%PDF-1.7 inventado".getBytes(StandardCharsets.UTF_8);
    /** Las 8 de la noche del 26 en Colombia, que en UTC ya es el 27. */
    private static final Instant AHORA = Instant.parse("2026-12-27T01:00:00Z");
    private static final Lider MARTA = Lider.nuevo(UUID.randomUUID(), "Marta Prueba", new CodigoLider(1), AHORA);

    @Test
    void sinFechaSeTomaElDiaDeHoyEnColombia() {
        assertThat(documento("lista.PDF", PDF).entregadoEl()).isEqualTo("2026-12-26");
    }

    @Test
    void noSePuedeEntregarEnElFuturo() {
        assertThatThrownBy(() -> Documento.nuevo(MARTA, "lista.pdf", PDF, LocalDate.parse("2026-12-27"), null, AHORA))
                .isInstanceOf(ReglaIncumplida.class).hasMessageContaining("posterior a hoy");
    }

    @Test
    void elMismoContenidoTieneLaMismaHuellaAunqueCambieElNombre() {
        assertThat(documento("a.pdf", PDF).huella()).isEqualTo(documento("b.pdf", PDF).huella());
    }

    @Test
    void rechazaLoQueNoSePuedeLeer() {
        rechaza("lista.heic", PDF, "formato");
        rechaza("sin-extension", PDF, "formato");
        rechaza("programa.pdf", new byte[] {'M', 'Z', 0, 0}, "por dentro no lo es");
        rechaza("lista.pdf", new byte[0], "vacío");
        rechaza("lista.pdf", Arrays.copyOf(PDF, Documento.TAMANO_MAXIMO + 1), "30 MB");
        rechaza(" ", PDF, "Falta el nombre");
    }

    @Test
    void paraRetirarHayQueDecirPorQueYSoloUnaVez() {
        Documento documento = documento("lista.pdf", PDF);
        assertThatThrownBy(() -> documento.retirar(" ", AHORA)).hasMessageContaining("por qué");
        Documento retirado = documento.retirar("Era de otro líder", AHORA);
        assertThatThrownBy(() -> retirado.retirar("otra vez", AHORA)).hasMessageContaining("ya estaba retirado");
    }

    private static Documento documento(String nombre, byte[] contenido) {
        return Documento.nuevo(MARTA, nombre, contenido, null, null, AHORA);
    }

    private static void rechaza(String nombre, byte[] contenido, String motivo) {
        assertThatThrownBy(() -> documento(nombre, contenido))
                .isInstanceOf(ReglaIncumplida.class).hasMessageContaining(motivo);
    }
}
