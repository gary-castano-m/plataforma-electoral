package co.plataformaelectoral.infraestructura.web;

import java.io.IOException;

import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.HttpMethod;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ProblemDetail;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.annotation.web.configuration.EnableWebSecurity;
import org.springframework.security.config.annotation.web.configurers.AbstractHttpConfigurer;
import org.springframework.security.config.annotation.web.configurers.CsrfConfigurer;
import org.springframework.security.config.annotation.web.configurers.HeadersConfigurer;
import org.springframework.security.web.SecurityFilterChain;
import org.springframework.web.servlet.config.annotation.InterceptorRegistry;
import org.springframework.web.servlet.config.annotation.WebMvcConfigurer;

import jakarta.servlet.DispatcherType;
import jakarta.servlet.http.HttpServletResponse;
import tools.jackson.databind.json.JsonMapper;

/**
 * Dos puertas seguidas. Spring Security es la de la calle: sin sesión no pasa nadie, y lo que cambia algo tiene que
 * venir de nuestra página. La {@link Porteria} es la de adentro: mira qué puede hacer cada uno y en cuál campaña.
 */
@Configuration
@EnableWebSecurity
class Seguridad implements WebMvcConfigurer {

    private final Porteria porteria;
    private final JsonMapper json;

    Seguridad(Porteria porteria, JsonMapper json) {
        this.porteria = porteria;
        this.json = json;
    }

    @Bean
    SecurityFilterChain puertaDeLaCalle(HttpSecurity http) {
        return http
                .authorizeHttpRequests(rutas -> rutas
                        .dispatcherTypeMatchers(DispatcherType.ERROR, DispatcherType.FORWARD).permitAll()
                        .requestMatchers(HttpMethod.POST, "/api/sesion").permitAll()
                        // La página para probar la API. Muestra qué operaciones hay, no datos.
                        .requestMatchers("/", "/swagger-ui/**", "/v3/api-docs/**").permitAll()
                        .anyRequest().authenticated())
                // Otra página abierta en el mismo navegador podría mandar peticiones con la cookie de la sesión. Por eso
                // se pide también un dato que solo nuestra página puede leer, y que viaja en una cabecera.
                .csrf(CsrfConfigurer::spa)
                // Las hojas se ven dentro de la pantalla de revisión, que es de esta misma dirección.
                .headers(cabeceras -> cabeceras.frameOptions(HeadersConfigurer.FrameOptionsConfig::sameOrigin))
                .exceptionHandling(errores -> errores
                        .authenticationEntryPoint((pedido, respuesta, error) ->
                                contestar(respuesta, HttpStatus.UNAUTHORIZED, "Entra con tu usuario y tu contraseña."))
                        .accessDeniedHandler((pedido, respuesta, error) ->
                                contestar(respuesta, HttpStatus.FORBIDDEN, "La página estaba vencida. Intenta otra vez.")))
                // Entrar y salir los atiende SesionController.
                .formLogin(AbstractHttpConfigurer::disable)
                .httpBasic(AbstractHttpConfigurer::disable)
                .logout(AbstractHttpConfigurer::disable)
                .requestCache(AbstractHttpConfigurer::disable)
                .build();
    }

    @Override
    public void addInterceptors(InterceptorRegistry registro) {
        registro.addInterceptor(porteria).addPathPatterns("/api/**").excludePathPatterns("/api/sesion", "/api/sesion/**");
    }

    private void contestar(HttpServletResponse respuesta, HttpStatus codigo, String mensaje) throws IOException {
        respuesta.setStatus(codigo.value());
        respuesta.setContentType(MediaType.APPLICATION_PROBLEM_JSON_VALUE);
        json.writeValue(respuesta.getOutputStream(), ProblemDetail.forStatusAndDetail(codigo, mensaje));
    }
}
