package co.plataformaelectoral.dominio;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.time.Instant;
import java.time.LocalDate;
import java.util.UUID;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.EnumSource;
import org.junit.jupiter.params.provider.ValueSource;

class ApoyoTest {

    private static final Instant AHORA = Instant.parse("2027-01-15T15:00:00Z");
    private static final Procedencia HOY = Procedencia.de(null, null, null, null, LocalDate.of(2027, 1, 15));
    private static final Instant DESPUES = AHORA.plusSeconds(60);
    private final Lider lider = Lider.nuevo(UUID.randomUUID(), "Marta Prueba", new CodigoLider(1), AHORA);

    @ParameterizedTest
    @EnumSource(names = {"DIGITACION", "ARCHIVO"})
    void loEscritoEntraConfirmado(Origen origen) {
        Apoyo apoyo = Apoyo.nuevo(lider, datos("1.900.000.101", " Ana  Prueba "), origen, HOY, AHORA);

        assertThat(apoyo.estado()).isEqualTo(EstadoApoyo.CONFIRMADO);
        assertThat(apoyo.cedula()).isEqualTo(new Cedula("1900000101"));
        assertThat(apoyo.nombre()).isEqualTo("Ana Prueba");
    }

    @ParameterizedTest
    @EnumSource(names = {"FOTO", "VOZ"})
    void loQueLeyoUnaMaquinaSiempreSeRevisaAunqueSeVeaBien(Origen origen) {
        assertThat(Apoyo.nuevo(lider, datos("1900000101", "Ana Prueba"), origen, HOY, AHORA).estado())
                .isEqualTo(EstadoApoyo.POR_REVISAR);
    }

    @Test
    void unaCedulaDudosaEnUnArchivoNoSePierdeQuedaPorRevisar() {
        Apoyo apoyo = Apoyo.nuevo(lider, datos("3000000003", "Ana Prueba"), Origen.ARCHIVO, HOY, AHORA);

        assertThat(apoyo.estado()).isEqualTo(EstadoApoyo.POR_REVISAR);
        assertThat(apoyo.cedula()).isNull();
        assertThat(apoyo.cedulaLeida()).isEqualTo("3000000003");
    }

    @Test
    void quitaElCaracterNuloQueTraenAlgunosPdf() {
        Apoyo apoyo = Apoyo.nuevo(lider, datos("1900000101", "Ana\0 Prueba"), Origen.ARCHIVO, HOY, AHORA);

        assertThat(apoyo.nombre()).isEqualTo("Ana Prueba");
        assertThat(apoyo.nombreLeido()).isEqualTo("Ana Prueba");
    }

    @Test
    void aQuienDigitaSeLeDevuelveElError() {
        assertThatThrownBy(() -> Apoyo.nuevo(lider, datos("123", "Ana Prueba"), Origen.DIGITACION, HOY, AHORA))
                .isInstanceOf(ReglaIncumplida.class);
        assertThatThrownBy(() -> Apoyo.nuevo(lider, datos("1900000101", " "), Origen.DIGITACION, HOY, AHORA))
                .isInstanceOf(ReglaIncumplida.class);
    }

    @Test
    void confirmarCorrigeSinBorrarLoQueSeLeyo() {
        Apoyo leido = Apoyo.nuevo(lider, datos("7900000101", "Ana Prueva"), Origen.FOTO, HOY, AHORA);

        Apoyo confirmado = leido.confirmar(datos("1900000101", "Ana Prueba"), DESPUES);

        assertThat(confirmado.estado()).isEqualTo(EstadoApoyo.CONFIRMADO);
        assertThat(confirmado.cedula().numero()).isEqualTo("1900000101");
        assertThat(confirmado.cedulaLeida()).isEqualTo("7900000101");
        assertThat(confirmado.nombreLeido()).isEqualTo("Ana Prueva");
        assertThat(confirmado.revisadoEn()).isEqualTo(DESPUES);
    }

    @Test
    void paraDescartarHayQueDecirPorQue() {
        Apoyo leido = Apoyo.nuevo(lider, datos("", ""), Origen.FOTO, HOY, AHORA);

        assertThatThrownBy(() -> leido.descartar(" ", DESPUES)).isInstanceOf(ReglaIncumplida.class);
        assertThat(leido.descartar("Renglón tachado", DESPUES).motivoDescarte()).isEqualTo("Renglón tachado");
    }

    @Test
    void laFechaDeEntregaNoPuedeSerFutura() {
        LocalDate hoy = LocalDate.of(2027, 1, 15);

        assertThatThrownBy(() -> Procedencia.de(hoy.plusDays(1), null, null, null, hoy)).isInstanceOf(ReglaIncumplida.class);
        assertThatThrownBy(() -> Procedencia.de(hoy, null, 2, null, hoy)).isInstanceOf(ReglaIncumplida.class);
        assertThat(Procedencia.de(null, null, null, null, hoy).entregadoEl()).isEqualTo(hoy);
    }

    @Test
    void noSeRevisaDosVeces() {
        Apoyo descartado = Apoyo.nuevo(lider, datos("", ""), Origen.FOTO, HOY, AHORA).descartar("Renglón tachado", DESPUES);

        assertThatThrownBy(() -> descartado.confirmar(datos("1900000101", "Ana Prueba"), DESPUES))
                .isInstanceOf(ReglaIncumplida.class);
    }

    @Test
    void elCelularYElPuestoSonOpcionales() {
        Apoyo apoyo = Apoyo.nuevo(lider, new DatosApoyo("1900000101", "Ana", "", null), Origen.DIGITACION, HOY, AHORA);

        assertThat(apoyo.estado()).isEqualTo(EstadoApoyo.CONFIRMADO);
        assertThat(apoyo.celular()).isNull();
        assertThat(apoyo.puestoReportado()).isNull();
    }

    @ParameterizedTest
    @ValueSource(strings = {"3000000001", "300 000 0001", "300-000-0001", "+57 300 000 0001", "573000000001"})
    void elCelularQuedaSiempreEscritoIgual(String escrito) {
        assertThat(conCelular(escrito, Origen.DIGITACION).celular()).isEqualTo("3000000001");
    }

    @Test
    void unCelularMalLeidoNoMandaElApoyoARevision() {
        Apoyo apoyo = conCelular("30000", Origen.ARCHIVO);

        assertThat(apoyo.estado()).isEqualTo(EstadoApoyo.CONFIRMADO);
        assertThat(apoyo.celular()).isEqualTo("30000");
        assertThatThrownBy(() -> conCelular("30000", Origen.DIGITACION)).isInstanceOf(ReglaIncumplida.class);
    }

    @Test
    void alConfirmarLoOpcionalSeConservaSeCorrigeOSeBorra() {
        Apoyo leido = Apoyo.nuevo(
                lider, new DatosApoyo("1900000101", "Ana", "3000000001", "Colegio"), Origen.FOTO, HOY, AHORA);

        assertThat(leido.confirmar(datos("1900000101", "Ana"), DESPUES).celular()).isEqualTo("3000000001");
        Apoyo corregido = leido.confirmar(new DatosApoyo("1900000101", "Ana", "", "Colegio de Prueba"), DESPUES);
        assertThat(corregido.celular()).isNull();
        assertThat(corregido.puestoReportado()).isEqualTo("Colegio de Prueba");
    }

    private Apoyo conCelular(String celular, Origen origen) {
        return Apoyo.nuevo(lider, new DatosApoyo("1900000101", "Ana", celular, null), origen, HOY, AHORA);
    }

    private static DatosApoyo datos(String cedula, String nombre) {
        return new DatosApoyo(cedula, nombre, null, null);
    }
}
