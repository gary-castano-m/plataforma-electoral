package co.plataformaelectoral.infraestructura;

import static org.assertj.core.api.Assertions.assertThat;

import java.net.CookieManager;
import java.net.HttpCookie;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.web.server.LocalServerPort;
import org.springframework.boot.testcontainers.service.connection.ServiceConnection;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;
import org.testcontainers.postgresql.PostgreSQLContainer;

import co.plataformaelectoral.aplicacion.GestionUsuarios;

/** Las cookies de verdad, por la red, como las ve un navegador. */
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
@Testcontainers
class SesionPorHttpTest {

    @Container
    @ServiceConnection
    static final PostgreSQLContainer BASE = new PostgreSQLContainer("postgres:18");

    @LocalServerPort
    int puerto;

    @Autowired
    GestionUsuarios usuarios;

    private final CookieManager cookies = new CookieManager();
    private final HttpClient cliente = HttpClient.newBuilder().cookieHandler(cookies).build();

    @Test
    void entrarComoLoHaceLaWeb() throws Exception {
        String clave = usuarios.prepararAdministrador("gary", true).orElseThrow().clave();
        String credenciales = "{\"usuario\":\"Gary\",\"clave\":\"" + clave + "\"}";

        // La primera respuesta es un 401, pero ya trae el dato que después hay que devolver en la cabecera.
        assertThat(pedir("GET", "/api/sesion", null, false).statusCode()).isEqualTo(401);
        // Otra página puede hacer que el navegador mande la cookie, pero no puede leerla para llenar la cabecera.
        HttpResponse<String> sinCabecera = pedir("POST", "/api/sesion", credenciales, false);
        assertThat(sinCabecera.statusCode()).isEqualTo(403);
        assertThat(sinCabecera.headers().firstValue("Content-Type").orElseThrow()).startsWith("application/problem+json");

        HttpResponse<String> entro = pedir("POST", "/api/sesion", credenciales, true);
        assertThat(entro.statusCode()).isEqualTo(200);
        assertThat(entro.headers().allValues("Set-Cookie")).anySatisfy(
                cookie -> assertThat(cookie).startsWith("SESION=").contains("HttpOnly", "SameSite=Strict"));
        assertThat(pedir("GET", "/api/sesion", null, false).body()).contains("\"rol\":\"ADMINISTRADOR\"");

        assertThat(pedir("DELETE", "/api/sesion", null, false).statusCode()).isEqualTo(403);
        assertThat(pedir("DELETE", "/api/sesion", null, true).statusCode()).isEqualTo(204);
        assertThat(pedir("GET", "/api/sesion", null, false).statusCode()).isEqualTo(401);
    }

    private HttpResponse<String> pedir(String metodo, String ruta, String cuerpo, boolean conCabecera) throws Exception {
        HttpRequest.Builder pedido = HttpRequest.newBuilder(URI.create("http://localhost:" + puerto + ruta))
                .method(metodo, cuerpo == null
                        ? HttpRequest.BodyPublishers.noBody() : HttpRequest.BodyPublishers.ofString(cuerpo))
                .header("Content-Type", "application/json");
        if (conCabecera) {
            pedido.header("X-XSRF-TOKEN", cookies.getCookieStore().getCookies().stream()
                    .filter(cookie -> cookie.getName().equals("XSRF-TOKEN"))
                    .map(HttpCookie::getValue).findFirst().orElseThrow());
        }
        return cliente.send(pedido.build(), HttpResponse.BodyHandlers.ofString());
    }
}
