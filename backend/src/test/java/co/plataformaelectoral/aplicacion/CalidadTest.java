package co.plataformaelectoral.aplicacion;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.Test;

import co.plataformaelectoral.dominio.UmbralCalidad;

class CalidadTest {

    private static final UmbralCalidad UMBRAL = new UmbralCalidad(70, 30);

    @Test
    void quienTraeGenteDeVariasPartesNoQuedaMalYElQueFallaSi() {
        // El ejemplo que aprobó Gary: 100 registros cada uno, en una campaña de edil.
        Calidad marta = new Calidad(90, 6, 4, 0, 40, 0, 0);
        Calidad pedro = new Calidad(50, 30, 20, 0, 50, 0, 0);

        assertThat(marta.porcentaje()).isEqualTo(90);
        assertThat(marta.aprovechamiento()).isEqualTo(44.4);
        assertThat(marta.porReevaluar(UMBRAL)).isFalse();
        assertThat(marta.explicacion()).isEqualTo("De 100: 90 aparecen en el censo, voten donde voten, y 6 no aparecen. "
                + "4 tienen la cédula mal escrita en la hoja.");
        assertThat(marta.explicacionDelAprovechamiento())
                .isEqualTo("De 90 que aparecen en el censo, 40 votan en el territorio de esta campaña.");

        assertThat(pedro.porcentaje()).isEqualTo(50);
        assertThat(pedro.aprovechamiento()).isEqualTo(100);
        assertThat(pedro.porReevaluar(UMBRAL)).isTrue();
    }

    @Test
    void conPocosConsultadosNoSeJuzgaANadie() {
        assertThat(new Calidad(2, 27, 0, 0, 2, 0, 0).porReevaluar(UMBRAL)).isFalse();
        assertThat(new Calidad(2, 28, 0, 0, 2, 0, 0).porReevaluar(UMBRAL)).isTrue();
        assertThat(new Calidad(0, 0, 50, 0, 0, 0, 0).porReevaluar(UMBRAL)).isFalse();
    }

    @Test
    void justoEnElMinimoNoSeReevalua() {
        assertThat(new Calidad(70, 30, 0, 0, 70, 0, 0).porReevaluar(UMBRAL)).isFalse();
    }

    @Test
    void mientrasFaltenConsultasLosMalEscritosNoPesanDeMas() {
        Calidad aMedias = new Calidad(30, 0, 30, 240, 30, 0, 0);
        assertThat(aMedias.porcentaje()).isEqualTo(90);
        assertThat(aMedias.esEstimada()).isTrue();
        assertThat(aMedias.explicacion()).contains("30 de 270", "estimación");
        assertThat(aMedias.porReevaluar(UMBRAL)).isFalse();
    }

    @Test
    void sinConsultarTodaviaNoSeSabe() {
        Calidad sinConsultar = new Calidad(0, 0, 3, 40, 0, 0, 0);
        assertThat(sinConsultar.porcentaje()).isNull();
        assertThat(sinConsultar.aprovechamiento()).isNull();
        assertThat(sinConsultar.porReevaluar(UMBRAL)).isFalse();
        assertThat(sinConsultar.explicacion()).startsWith("Todavía no se sabe");
        assertThat(Calidad.NADA.porcentaje()).isNull();
        assertThat(Calidad.NADA.explicacion()).isEqualTo("Todavía no hay registros para medir.");
    }

    @Test
    void unPuestoSinLocalidadNoCuentaNiAFavorNiEnContra() {
        Calidad c = new Calidad(10, 0, 0, 0, 4, 5, 0);
        assertThat(c.aprovechamiento()).isEqualTo(80);
        assertThat(c.explicacionDelAprovechamiento()).contains("De 5 falta decir");
    }
}
