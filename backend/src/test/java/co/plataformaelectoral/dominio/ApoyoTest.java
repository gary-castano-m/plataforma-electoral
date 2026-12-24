package co.plataformaelectoral.dominio;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.time.Instant;
import java.util.UUID;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.EnumSource;

class ApoyoTest {

    private static final Instant AHORA = Instant.parse("2027-01-15T15:00:00Z");
    private static final Instant DESPUES = AHORA.plusSeconds(60);
    private final Lider lider = Lider.nuevo(UUID.randomUUID(), "Marta Prueba", AHORA);

    @ParameterizedTest
    @EnumSource(names = {"DIGITACION", "ARCHIVO"})
    void loEscritoEntraConfirmado(Origen origen) {
        Apoyo apoyo = Apoyo.nuevo(lider, "1.900.000.101", " Ana  Prueba ", origen, AHORA);

        assertThat(apoyo.estado()).isEqualTo(EstadoApoyo.CONFIRMADO);
        assertThat(apoyo.cedula()).isEqualTo(new Cedula("1900000101"));
        assertThat(apoyo.nombre()).isEqualTo("Ana Prueba");
    }

    @ParameterizedTest
    @EnumSource(names = {"FOTO", "VOZ"})
    void loQueLeyoUnaMaquinaSiempreSeRevisaAunqueSeVeaBien(Origen origen) {
        assertThat(Apoyo.nuevo(lider, "1900000101", "Ana Prueba", origen, AHORA).estado())
                .isEqualTo(EstadoApoyo.POR_REVISAR);
    }

    @Test
    void unaCedulaDudosaEnUnArchivoNoSePierdeQuedaPorRevisar() {
        Apoyo apoyo = Apoyo.nuevo(lider, "3000000003", "Ana Prueba", Origen.ARCHIVO, AHORA);

        assertThat(apoyo.estado()).isEqualTo(EstadoApoyo.POR_REVISAR);
        assertThat(apoyo.cedula()).isNull();
        assertThat(apoyo.cedulaLeida()).isEqualTo("3000000003");
    }

    @Test
    void quitaElCaracterNuloQueTraenAlgunosPdf() {
        Apoyo apoyo = Apoyo.nuevo(lider, "1900000101", "Ana\0 Prueba", Origen.ARCHIVO, AHORA);

        assertThat(apoyo.nombre()).isEqualTo("Ana Prueba");
        assertThat(apoyo.nombreLeido()).isEqualTo("Ana Prueba");
    }

    @Test
    void aQuienDigitaSeLeDevuelveElError() {
        assertThatThrownBy(() -> Apoyo.nuevo(lider, "123", "Ana Prueba", Origen.DIGITACION, AHORA))
                .isInstanceOf(ReglaIncumplida.class);
        assertThatThrownBy(() -> Apoyo.nuevo(lider, "1900000101", " ", Origen.DIGITACION, AHORA))
                .isInstanceOf(ReglaIncumplida.class);
    }

    @Test
    void confirmarCorrigeSinBorrarLoQueSeLeyo() {
        Apoyo leido = Apoyo.nuevo(lider, "7900000101", "Ana Prueva", Origen.FOTO, AHORA);

        Apoyo confirmado = leido.confirmar("1900000101", "Ana Prueba", DESPUES);

        assertThat(confirmado.estado()).isEqualTo(EstadoApoyo.CONFIRMADO);
        assertThat(confirmado.cedula().numero()).isEqualTo("1900000101");
        assertThat(confirmado.cedulaLeida()).isEqualTo("7900000101");
        assertThat(confirmado.nombreLeido()).isEqualTo("Ana Prueva");
        assertThat(confirmado.revisadoEn()).isEqualTo(DESPUES);
    }

    @Test
    void noSeRevisaDosVeces() {
        Apoyo descartado = Apoyo.nuevo(lider, "", "", Origen.FOTO, AHORA).descartar(DESPUES);

        assertThatThrownBy(() -> descartado.confirmar("1900000101", "Ana Prueba", DESPUES))
                .isInstanceOf(ReglaIncumplida.class);
    }
}
