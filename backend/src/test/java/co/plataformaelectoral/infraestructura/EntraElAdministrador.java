package co.plataformaelectoral.infraestructura;

import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.boot.webmvc.test.autoconfigure.MockMvcBuilderCustomizer;
import org.springframework.context.annotation.Bean;
import org.springframework.http.MediaType;
import org.springframework.mock.web.MockHttpSession;
import org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors;
import org.springframework.security.test.web.servlet.setup.SecurityMockMvcConfigurers;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.request.MockMvcRequestBuilders;
import org.springframework.test.web.servlet.request.RequestPostProcessor;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.web.context.WebApplicationContext;

import co.plataformaelectoral.aplicacion.ClaveEntregada;
import co.plataformaelectoral.aplicacion.GestionUsuarios;

/**
 * Las pruebas que no son de permisos corren como el administrador. Entra de verdad, con su contraseña, la primera vez
 * que se pide algo.
 */
@TestConfiguration
class EntraElAdministrador {

    static final String CLAVE = "tres gatos en la azotea";

    @Bean
    MockMvcBuilderCustomizer comoAdministrador(WebApplicationContext contexto) {
        RequestPostProcessor conSuSesion = new RequestPostProcessor() {
            private MockHttpSession sesion;

            @Override
            public org.springframework.mock.web.MockHttpServletRequest postProcessRequest(
                    org.springframework.mock.web.MockHttpServletRequest pedido) {
                if (sesion == null) {
                    sesion = entrar(contexto);
                }
                pedido.setSession(sesion);
                return pedido;
            }
        };
        return constructor -> constructor.defaultRequest(MockMvcRequestBuilders.get("/")
                .with(SecurityMockMvcRequestPostProcessors.csrf()).with(conSuSesion));
    }

    static MockHttpSession entrar(WebApplicationContext contexto) {
        GestionUsuarios usuarios = contexto.getBean(GestionUsuarios.class);
        ClaveEntregada temporal = usuarios.prepararAdministrador("gary", true).orElseThrow();
        MockMvc http = MockMvcBuilders.webAppContextSetup(contexto).apply(SecurityMockMvcConfigurers.springSecurity()).build();
        MockHttpSession sesion = new MockHttpSession();
        try {
            http.perform(MockMvcRequestBuilders.post("/api/sesion").session(sesion)
                    .with(SecurityMockMvcRequestPostProcessors.csrf()).contentType(MediaType.APPLICATION_JSON)
                    .content("{\"usuario\":\"gary\",\"clave\":\"" + temporal.clave() + "\"}"));
            http.perform(MockMvcRequestBuilders.put("/api/sesion/clave").session(sesion)
                    .with(SecurityMockMvcRequestPostProcessors.csrf()).contentType(MediaType.APPLICATION_JSON)
                    .content("{\"actual\":\"" + temporal.clave() + "\",\"nueva\":\"" + CLAVE + "\"}"));
        } catch (Exception error) {
            throw new IllegalStateException(error);
        }
        return sesion;
    }
}
