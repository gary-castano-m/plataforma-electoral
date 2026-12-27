package co.plataformaelectoral;

import java.time.Clock;
import java.time.LocalDate;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.context.annotation.Bean;

import co.plataformaelectoral.dominio.CensoDefinitivo;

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
}
