package co.plataformaelectoral.dominio;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.time.Instant;
import java.time.LocalDate;
import java.util.UUID;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

import co.plataformaelectoral.dominio.ConsultaCenso.Contraste;
import co.plataformaelectoral.dominio.ConsultaCenso.Resultado;

class ConsultaCensoTest {

    @ParameterizedTest
    @CsvSource({
            "Colegio Inventado de la Loma, COINCIDE",
            "inventádo loma, COINCIDE",
            "Colegio Otro Barrio, DISTINTO",
            "San Pedro, DISTINTO",
            "Colegio, SIN_DATO",
            ", SIN_DATO"
    })
    void comparaElPuestoDeLaHojaConElOficial(String enLaHoja, Contraste esperado) {
        assertThat(consulta(Resultado.EN_CENSO, "CARTAGENA", "I.E. SAN INVENTADO DE LA LOMA").contrastar(enLaHoja))
                .isEqualTo(esperado);
    }

    @Test
    void enElCensoTieneQueDecirDondeVota() {
        assertThatThrownBy(() -> consulta(Resultado.EN_CENSO, "CARTAGENA", " ")).isInstanceOf(ReglaIncumplida.class);
        assertThat(consulta(Resultado.FUERA_DEL_CENSO, null, null).contrastar("Colegio Inventado"))
                .isEqualTo(Contraste.SIN_DATO);
    }

    @Test
    void elCensoDefinitivoEmpiezaConElDiaEnColombia() {
        CensoDefinitivo censo = new CensoDefinitivo(LocalDate.of(2027, 9, 30));

        // Las 11 de la noche del 29 en Colombia ya es 30 en UTC.
        assertThat(censo.rigeEn(Instant.parse("2027-09-30T04:00:00Z"))).isFalse();
        assertThat(censo.rigeEn(Instant.parse("2027-09-30T05:00:00Z"))).isTrue();
    }

    private static ConsultaCenso consulta(Resultado resultado, String municipio, String puesto) {
        return ConsultaCenso.nueva(UUID.randomUUID(), "1900000101", resultado, "BOLIVAR", municipio, puesto,
                null, "4", null, "Gary", Instant.EPOCH);
    }
}
