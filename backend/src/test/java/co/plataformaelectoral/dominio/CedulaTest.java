package co.plataformaelectoral.dominio;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.NullAndEmptySource;
import org.junit.jupiter.params.provider.ValueSource;

class CedulaTest {

    @Test
    void quitaLosPuntosYLosEspacios() {
        assertThat(Cedula.de(" 1.900.000.101 ")).isEqualTo(new Cedula("1900000101"));
    }

    @ParameterizedTest
    @ValueSource(strings = {"900001", "9000001", "90000001", "1900000101"})
    void aceptaDeSeisAOchoDigitosYDeDiezSiEmpiezaPorUno(String numero) {
        assertThat(Cedula.siEsValida(numero)).isPresent();
    }

    @ParameterizedTest
    @NullAndEmptySource
    @ValueSource(strings = {
        "90001",        // 5 dígitos: le falta uno
        "190000010",    // 9 dígitos: a una de 10 se le perdió uno
        "3000000003",   // 10 dígitos que empiezan por 3: es un celular
        "19000001011",  // 11 dígitos
        "0900001",      // ninguna empieza por 0
        "19OO000101",   // letras O donde van ceros
        "-900001"
    })
    void rechazaLoQueNoTieneFormaDeCedula(String texto) {
        assertThat(Cedula.siEsValida(texto)).isEmpty();
        assertThatThrownBy(() -> Cedula.de(texto)).isInstanceOf(ReglaIncumplida.class);
    }

    @ParameterizedTest
    @CsvSource({
        "190000010, tiene 9 dígitos",
        "12.345, tiene 5 dígitos",
        "3000000003, parece un celular",
        "7900000101, tiene 10 dígitos y no empieza por 1",
        "0900001, empieza por 0",
        "19OO000101, no es un número"
    })
    void explicaPorQueUnNumeroNoPuedeSerUnaCedula(String texto, String defecto) {
        assertThat(Cedula.defecto(texto)).isEqualTo(defecto);
    }
}
