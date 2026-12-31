package co.plataformaelectoral.aplicacion;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.Test;

class TotalesTest {

    @Test
    void elAprovechamientoEsLoQueSirveDeTodoLoEntregado() {
        // El ejemplo de Gary: de 100, 60 votan en la zona de la campaña, 25 en otra parte y 15 están mal.
        Totales marta = new Totales(58, 0, 2, 0, 0, 0, 0, 5, 10, 25, 0);

        assertThat(marta.aprovechamiento()).isEqualTo(60);
        assertThat(marta.explicacionDelAprovechamiento())
                .isEqualTo("60 de 100 entregados le sirven a esta campaña: pueden votar en su territorio.");
    }

    @Test
    void mientrasFaltenConsultasSoloEntraLoComprobadoYSeDiceHastaDondeLlega() {
        Totales aMedias = new Totales(30, 35, 5, 0, 0, 3, 0, 0, 7, 20, 40);

        assertThat(aMedias.cuentan()).isEqualTo(70);
        assertThat(aMedias.aprovechamiento()).isEqualTo(30);
        assertThat(aMedias.explicacionDelAprovechamiento()).isEqualTo("30 de 100 entregados ya se sabe que le sirven a esta "
                + "campaña. 43 registros faltan por comprobar: puede subir hasta 73 %.");
    }

    @Test
    void sinConsultarNadaNoSeInventaUnNumero() {
        Totales nuevo = new Totales(0, 20, 0, 0, 2, 0, 0, 2, 0, 0, 20);

        assertThat(nuevo.aprovechamiento()).isNull();
        assertThat(nuevo.explicacionDelAprovechamiento())
                .isEqualTo("De 24 entregados, falta comprobar 20. Puede llegar hasta 83,3 %.");
        assertThat(new Totales(0, 0, 0, 0, 0, 0, 0, 2, 0, 0, 0).aprovechamiento()).isZero();
        assertThat(Totales.NADA.aprovechamiento()).isNull();
    }
}
