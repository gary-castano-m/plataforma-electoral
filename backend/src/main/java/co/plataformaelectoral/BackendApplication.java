package co.plataformaelectoral;

import java.time.Clock;
import java.time.LocalDate;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.context.annotation.Bean;

import co.plataformaelectoral.dominio.CensoDefinitivo;
import co.plataformaelectoral.dominio.UmbralCalidad;

@SpringBootApplication
public class BackendApplication {

    public static void main(String[] args) {
        SpringApplication.run(BackendApplication.class, args);
    }

    @Bean
    Clock reloj() {
        return Clock.systemUTC();
    }

    @Bean
    CensoDefinitivo censoDefinitivo(@Value("${plataforma.validacion.censo-definitivo-desde}") LocalDate desde) {
        return new CensoDefinitivo(desde);
    }

    @Bean
    UmbralCalidad umbralCalidad(
            @Value("${plataforma.calidad.minima}") double minima,
            @Value("${plataforma.calidad.minimo-consultados}") int minimoConsultados) {
        return new UmbralCalidad(minima, minimoConsultados);
    }
}
