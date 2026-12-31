package co.plataformaelectoral.infraestructura;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.List;
import java.util.Map;
import java.util.TreeMap;
import java.util.TreeSet;
import java.util.UUID;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.testcontainers.service.connection.ServiceConnection;
import org.springframework.http.HttpMethod;
import org.springframework.http.MediaType;
import org.springframework.mock.web.MockHttpServletResponse;
import org.springframework.mock.web.MockHttpSession;
import org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors;
import org.springframework.security.test.web.servlet.setup.SecurityMockMvcConfigurers;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;
import org.springframework.test.web.servlet.request.MockMvcRequestBuilders;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.web.context.WebApplicationContext;
import org.springframework.web.servlet.mvc.method.annotation.RequestMappingHandlerMapping;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;
import org.testcontainers.postgresql.PostgreSQLContainer;

import com.jayway.jsonpath.JsonPath;

import tools.jackson.databind.json.JsonMapper;

/** Que cada uno pueda lo suyo y nada más. Recorre todas las rutas que existan, también las que se agreguen después. */
@SpringBootTest
@Testcontainers
class PermisosTest {

    @Container
    @ServiceConnection
    static final PostgreSQLContainer BASE = new PostgreSQLContainer("postgres:18");

    /** Escrito a mano, para que darle algo más a un cliente sea siempre una decisión y no un descuido. */
    private static final List<String> LO_DEL_CANDIDATO = List.of(
            "GET /api/campanas",
            "GET /api/campanas/{campanaId}/apoyos",
            "GET /api/campanas/{campanaId}/calidad",
            "GET /api/campanas/{campanaId}/explicacion",
            "GET /api/campanas/{campanaId}/grupos",
            "GET /api/campanas/{campanaId}/grupos/resumen",
            "GET /api/campanas/{campanaId}/lideres",
            "GET /api/campanas/{campanaId}/reporte",
            "GET /api/campanas/{campanaId}/resumen",
            "GET /api/partidos",
            "GET /api/puestos");

    private static final List<String> LO_QUE_AGREGA_SU_ASISTENTE = List.of(
            "GET /api/campanas/{campanaId}/documentos",
            "GET /api/campanas/{campanaId}/documentos/{documentoId}/archivo",
            "GET /api/campanas/{campanaId}/lideres/directorio",
            "POST /api/campanas/{campanaId}/lideres",
            "POST /api/campanas/{campanaId}/lideres/{liderId}/documentos");

    private static final String CLAVE = "cuatro mangos bien maduros";
    private static MockHttpSession gary;

    @Autowired
    WebApplicationContext contexto;

    @Autowired
    JsonMapper json;

    @Autowired
    JdbcClient jdbc;

    @Autowired
    @Qualifier("requestMappingHandlerMapping")
    RequestMappingHandlerMapping mapa;

    private MockMvc http;
    private String deEva;
    private String deLuis;

    @BeforeEach
    void dosCampanasRivales() {
        http = MockMvcBuilders.webAppContextSetup(contexto).apply(SecurityMockMvcConfigurers.springSecurity()).build();
        if (gary == null) {
            gary = EntraElAdministrador.entrar(contexto);
        }
        deEva = pedir(gary, "POST", "/api/campanas", Map.of("nombre", "Campaña de Eva")).leer("$.id");
        deLuis = pedir(gary, "POST", "/api/campanas", Map.of("nombre", "Campaña de Luis")).leer("$.id");
    }

    @Test
    void sinEntrarNoSePuedeNada() {
        rutas().forEach(ruta -> assertThat(probar(new MockHttpSession(), ruta, deEva)).as(ruta).isEqualTo(401));
        assertThat(pedir(new MockHttpSession(), "GET", "/api/lo-que-sea", null).codigo).isEqualTo(401);
    }

    @Test
    void nadieLlegaALaCampanaDeOtroNiSabeQueExiste() {
        for (String rol : List.of("CLIENTE", "ASISTENTE_DE_CLIENTE", "ASISTENTE")) {
            MockHttpSession suya = entraUno(rol, deEva);
            for (String ruta : rutas()) {
                if (ruta.contains("{campanaId}")) {
                    assertThat(probar(suya, ruta, deLuis)).as(rol + " " + ruta).isEqualTo(404);
                }
            }
            Respuesta ajena = pedir(suya, "GET", "/api/campanas/" + deLuis + "/lideres", null);
            Respuesta inventada = pedir(suya, "GET", "/api/campanas/" + UUID.randomUUID() + "/lideres", null);
            assertThat(ajena.<String>leer("$.detail")).isEqualTo(inventada.leer("$.detail"));
            assertThat(pedir(suya, "GET", "/api/campanas/no-es-un-id/lideres", null).codigo).isEqualTo(404);
            assertThat(pedir(suya, "GET", "/api/campanas", null).<List<String>>leer("$[*].nombre"))
                    .containsExactly("Campaña de Eva");
        }
    }

    @Test
    void elCandidatoSoloMiraYSuAsistenteAdemasRecibe() {
        assertThat(loQuePuede("CLIENTE")).containsExactlyInAnyOrderElementsOf(LO_DEL_CANDIDATO);

        TreeSet<String> delAsistente = new TreeSet<>(LO_DEL_CANDIDATO);
        delAsistente.addAll(LO_QUE_AGREGA_SU_ASISTENTE);
        assertThat(loQuePuede("ASISTENTE_DE_CLIENTE")).containsExactlyInAnyOrderElementsOf(delAsistente);
    }

    @Test
    void elAsistenteTrabajaTodoLoDeSuCampanaPeroNoLoQueComparaCampanas() {
        TreeSet<String> cerrado = new TreeSet<>(rutas());
        cerrado.removeAll(loQuePuede("ASISTENTE"));

        assertThat(cerrado).allMatch(ruta -> ruta.contains("/api/alertas") || ruta.contains("/api/identidades")
                || ruta.contains("/api/usuarios") || ruta.equals("POST /api/campanas")
                || ruta.matches("PUT /api/campanas/\\{campanaId}/(territorio|ficha|estado)"));
        assertThat(cerrado).anyMatch(ruta -> ruta.contains("/api/alertas"))
                .anyMatch(ruta -> ruta.contains("/api/identidades/directorio"));
    }

    @Test
    void elAdministradorPuedeTodo() {
        assertThat(rutas()).allSatisfy(ruta -> assertThat(probar(gary, ruta, deEva)).as(ruta).isNotIn(401, 403));
    }

    @Test
    void quitarleUnaCampanaODesactivarloValeDeInmediato() {
        Respuesta creado = crear("ASISTENTE", deEva, deLuis);
        MockHttpSession sesion = primeraEntrada(creado);
        String id = creado.leer("$.usuario.id");
        assertThat(pedir(sesion, "GET", "/api/campanas/" + deLuis + "/lideres", null).codigo).isEqualTo(200);

        Map<String, Object> datos = Map.of("usuario", creado.leer("$.usuario.usuario"), "nombre", "Ana", "rol", "ASISTENTE",
                "campanas", List.of(deEva));
        assertThat(pedir(gary, "PUT", "/api/usuarios/" + id, datos).codigo).isEqualTo(200);
        assertThat(pedir(sesion, "GET", "/api/campanas/" + deLuis + "/lideres", null).codigo).isEqualTo(404);
        assertThat(pedir(sesion, "GET", "/api/campanas/" + deEva + "/lideres", null).codigo).isEqualTo(200);

        activar(id, false);
        assertThat(pedir(sesion, "GET", "/api/campanas/" + deEva + "/lideres", null).codigo).isEqualTo(401);
        assertThat(entrar(creado.leer("$.usuario.usuario"), CLAVE, new MockHttpSession()).codigo).isEqualTo(401);
        // Al activarlo puede volver a entrar, pero la sesión vieja no revive.
        activar(id, true);
        assertThat(pedir(sesion, "GET", "/api/campanas/" + deEva + "/lideres", null).codigo).isEqualTo(401);
        assertThat(entrar(creado.leer("$.usuario.usuario"), CLAVE, new MockHttpSession()).codigo).isEqualTo(200);
    }

    @Test
    void conLaClaveTemporalSoloSePuedeEscogerLaPropia() {
        Respuesta creado = crear("CLIENTE", deEva);
        String usuario = creado.leer("$.usuario.usuario");
        String temporal = creado.leer("$.claveTemporal");
        MockHttpSession sesion = new MockHttpSession();

        assertThat(entrar(usuario, temporal, sesion).<Boolean>leer("$.debeCambiarClave")).isTrue();
        assertThat(pedir(sesion, "GET", "/api/campanas", null).codigo).isEqualTo(403);
        assertThat(cambiarClave(sesion, "otra cosa", CLAVE).codigo).isEqualTo(403);
        assertThat(cambiarClave(sesion, temporal, "corta").codigo).isEqualTo(400);
        assertThat(cambiarClave(sesion, temporal, temporal).codigo).isEqualTo(400);
        assertThat(cambiarClave(sesion, temporal, CLAVE).codigo).isEqualTo(200);

        assertThat(pedir(sesion, "GET", "/api/campanas", null).codigo).isEqualTo(200);
        assertThat(entrar(usuario, temporal, new MockHttpSession()).codigo).isEqualTo(401);
    }

    @Test
    void cambiarLaClaveCierraLasDemasSesiones() {
        Respuesta creado = crear("CLIENTE", deEva);
        MockHttpSession una = primeraEntrada(creado);
        MockHttpSession otra = new MockHttpSession();
        entrar(creado.leer("$.usuario.usuario"), CLAVE, otra);

        assertThat(cambiarClave(una, CLAVE, "cinco iguanas en el patio").codigo).isEqualTo(200);

        assertThat(pedir(una, "GET", "/api/campanas", null).codigo).isEqualTo(200);
        assertThat(pedir(otra, "GET", "/api/campanas", null).codigo).isEqualTo(401);

        Respuesta nueva = pedir(gary, "POST", "/api/usuarios/" + creado.leer("$.usuario.id") + "/clave-temporal", null);
        assertThat(pedir(una, "GET", "/api/campanas", null).codigo).isEqualTo(401);
        assertThat(entrar(creado.leer("$.usuario.usuario"), nueva.leer("$.claveTemporal"), una).codigo).isEqualTo(200);
    }

    @Test
    void despuesDeCincoFallosHayQueEsperarAunqueLaClaveSeaLaCorrecta() {
        Respuesta creado = crear("CLIENTE", deEva);
        primeraEntrada(creado);
        String usuario = creado.leer("$.usuario.usuario");
        for (int i = 0; i < 5; i++) {
            assertThat(entrar(usuario, "no es esta clave", new MockHttpSession()).codigo).isEqualTo(401);
        }

        Respuesta bloqueado = entrar(usuario, CLAVE, new MockHttpSession());
        assertThat(bloqueado.codigo).isEqualTo(401);
        // Contesta igual que si el usuario no existiera.
        assertThat(bloqueado.<String>leer("$.detail"))
                .isEqualTo(entrar("nadie", CLAVE, new MockHttpSession()).leer("$.detail"));

        jdbc.sql("update usuario set bloqueado_hasta = now() - interval '1 second' where usuario = :usuario")
                .param("usuario", usuario).update();
        assertThat(entrar(usuario, CLAVE, new MockHttpSession()).codigo).isEqualTo(200);
    }

    @Test
    void salirCierraLaSesion() {
        MockHttpSession sesion = entraUno("CLIENTE", deEva);
        assertThat(pedir(sesion, "DELETE", "/api/sesion", null).codigo).isEqualTo(204);
        assertThat(sesion.isInvalid()).isTrue();
    }

    @Test
    void quedaAnotadoQuienHizoQue() {
        Respuesta creado = crear("ASISTENTE_DE_CLIENTE", deEva);
        MockHttpSession sesion = primeraEntrada(creado);
        String lider = pedir(sesion, "POST", "/api/campanas/" + deEva + "/lideres", Map.of("nombre", "Marta Prueba")).leer("$.id");
        Respuesta subido = subir(sesion, deEva, lider, "Otra Persona");
        pedir(sesion, "GET", "/api/campanas/" + deEva + "/resumen", null);
        pedir(sesion, "POST", "/api/campanas/" + deEva + "/documentos/" + subido.leer("$.id") + "/retiro", Map.of("motivo", "x"));

        // Lo recibió él, diga lo que diga la petición.
        assertThat(subido.<String>leer("$.recibidoPor")).isEqualTo("Persona de Prueba");
        Respuesta libro = pedir(gary, "GET", "/api/usuarios/" + creado.leer("$.usuario.id") + "/actividad", null);
        assertThat(libro.<List<String>>leer("$[*].accion")).containsExactly(
                "Subió un documento", "Inscribió a un líder o sublíder", "Cambió su contraseña", "Entró");
        assertThat(libro.<String>leer("$[0].campana")).isEqualTo("Campaña de Eva");
    }

    @Test
    void asignarUnListadoAOtraCampanaNoLaRevelaAQuienNoLaTiene() {
        territorio(deEva, "EDIL");
        territorio(deLuis, "GOBERNACION");
        MockHttpSession asistenteDeEva = entraUno("ASISTENTE_DE_CLIENTE", deEva);
        String marta = pedir(gary, "POST", "/api/campanas/" + deEva + "/lideres", Map.of("nombre", "Marta Prueba")).leer("$.id");
        String documentos = "/api/campanas/" + deEva + "/documentos/";
        String documento = subir(asistenteDeEva, deEva, marta, "x").leer("$.id");
        Map<String, Object> si = Map.of("autorizado", true);

        // Quien solo trabaja en una ni ve la otra ni puede nombrarla; y el del candidato no asigna.
        MockHttpSession soloEva = entraUno("ASISTENTE", deEva);
        assertThat(pedir(soloEva, "GET", documentos + documento + "/campanas", null).<List<Object>>leer("$")).isEmpty();
        assertThat(pedir(soloEva, "POST", documentos + documento + "/campanas/" + deLuis, si).codigo).isEqualTo(404);
        assertThat(pedir(asistenteDeEva, "POST", documentos + documento + "/campanas/" + deLuis, si).codigo).isEqualTo(403);

        MockHttpSession lasDos = primeraEntrada(crear("ASISTENTE", deEva, deLuis));
        assertThat(pedir(lasDos, "POST", documentos + documento + "/campanas/" + deLuis, Map.of()).codigo).isEqualTo(400);
        assertThat(pedir(lasDos, "POST", documentos + documento + "/campanas/" + deLuis, si).codigo).isEqualTo(204);
        assertThat(pedir(lasDos, "GET", documentos + documento + "/campanas", null).<List<String>>leer("$[*].estado"))
                .containsExactly("ASIGNADO");

        // El asistente de Luis ve un listado más, sin el nombre del asistente de Eva.
        String alla = "/api/campanas/" + deLuis;
        Respuesta loDeLuis = pedir(entraUno("ASISTENTE_DE_CLIENTE", deLuis), "GET", alla + "/documentos", null);
        assertThat(loDeLuis.<List<String>>leer("$[*].entregadoPor")).containsExactly("Marta Prueba");
        assertThat(loDeLuis.cuerpo).doesNotContain("Persona de Prueba", "Eva", deEva, documento);

        // Lee alguien que solo tiene la de Eva: los registros pasan a la de Luis, pero su revisión no.
        Map<String, Object> dudoso = Map.of("resultado", "DUDOSO", "cedula", "1900000701", "nombre", "Ana Prueba");
        assertThat(pedir(soloEva, "POST", documentos + documento + "/lectura", Map.of("renglones", List.of(dudoso, dudoso)))
                .codigo).isEqualTo(201);
        assertThat(estados(alla)).containsExactly("POR_REVISAR", "POR_REVISAR");
        List<String> registros = pedir(gary, "GET", "/api/campanas/" + deEva + "/apoyos", null).leer("$[*].id");
        Map<String, Object> correcto = Map.of("cedula", "1900000702", "nombre", "Ana Prueba");
        String confirmar = "/api/campanas/" + deEva + "/apoyos/%s/confirmacion";
        assertThat(pedir(soloEva, "POST", confirmar.formatted(registros.get(0)), correcto).codigo).isEqualTo(200);
        assertThat(estados(alla)).containsExactly("POR_REVISAR", "POR_REVISAR");
        // Con las dos asignadas, se revisa una sola vez.
        assertThat(pedir(lasDos, "POST", confirmar.formatted(registros.get(1)), correcto).codigo).isEqualTo(200);
        assertThat(estados(alla)).containsExactly("POR_REVISAR", "CONFIRMADO");
    }

    private List<String> estados(String campana) {
        return pedir(gary, "GET", campana + "/apoyos", null).leer("$[*].estado");
    }

    private void territorio(String campana, String cargo) {
        assertThat(pedir(gary, "PUT", "/api/campanas/" + campana + "/territorio", Map.of("cargo", cargo,
                "departamento", "Bolívar", "municipio", "Cartagena", "localidad", "De la Virgen")).codigo).isEqualTo(200);
    }

    @Test
    void lasReglasAlCrearUsuarios() {
        assertThat(crear("CLIENTE").codigo).isEqualTo(400);
        assertThat(crear("CLIENTE", deEva, deLuis).codigo).isEqualTo(400);
        assertThat(crear("ADMINISTRADOR").codigo).isEqualTo(409);
        assertThat(crear("CLIENTE", UUID.randomUUID().toString()).codigo).isEqualTo(404);
        assertThat(pedir(gary, "POST", "/api/usuarios", Map.of("usuario", "GARY", "nombre", "Otro", "rol", "ASISTENTE"))
                .codigo).isEqualTo(409);
        Respuesta creado = crear("CLIENTE", deEva);
        assertThat(creado.codigo).isEqualTo(201);
        // La contraseña no está en la base ni en la lista.
        String clave = creado.leer("$.claveTemporal");
        assertThat(jdbc.sql("select clave from usuario").query(String.class).list())
                .allMatch(guardada -> guardada.startsWith("{bcrypt}")).noneMatch(guardada -> guardada.contains(clave));
        assertThat(pedir(gary, "GET", "/api/usuarios", null).cuerpo).doesNotContain(clave, "bcrypt");
    }

    @Test
    void todaOperacionDicePorQuienSeDejaUsarYLasQueCambianAlgoSeAnotan() {
        mapa.getHandlerMethods().forEach((info, metodo) -> {
            String donde = metodo.toString();
            if (!info.toString().contains("/api/") || donde.contains("SesionController")) {
                return;
            }
            var exige = java.util.Arrays.stream(metodo.getMethod().getAnnotations())
                    .map(Object::toString).filter(a -> a.contains("Exige")).findFirst();
            assertThat(exige).as(donde).isPresent();
            if (!info.toString().contains("GET")) {
                assertThat(exige.get()).as("falta decir cómo se anota " + donde).doesNotContain("anota=\"\"");
            }
        });
    }

    private TreeSet<String> loQuePuede(String rol) {
        MockHttpSession sesion = entraUno(rol, deEva);
        TreeSet<String> puede = new TreeSet<>();
        for (String ruta : rutas()) {
            if (probar(sesion, ruta, deEva) != 403) {
                puede.add(ruta);
            }
        }
        return puede;
    }

    /** "GET /api/campanas/{campanaId}/lideres", una por operación. No están las de entrar y salir. */
    private TreeSet<String> rutas() {
        TreeSet<String> rutas = new TreeSet<>();
        mapa.getHandlerMethods().keySet().forEach(info -> info.getPatternValues().stream()
                .filter(ruta -> ruta.startsWith("/api/") && !ruta.startsWith("/api/sesion"))
                .forEach(ruta -> info.getMethodsCondition().getMethods().forEach(m -> rutas.add(m + " " + ruta))));
        assertThat(rutas).hasSizeGreaterThan(40);
        return rutas;
    }

    /** Lo demás de la ruta es inventado: aquí solo importa si la dejan pasar. */
    private int probar(MockHttpSession sesion, String operacion, String campana) {
        String[] partes = operacion.split(" ");
        String ruta = partes[1].replace("{campanaId}", campana).replaceAll("\\{[^}]+}", UUID.randomUUID().toString());
        if (partes[0].equals("POST") && ruta.endsWith("/documentos")) {
            return enviar(sesion, partes[0], ruta + "?nombre=x.pdf", MediaType.APPLICATION_OCTET_STREAM, "%PDF-x").codigo;
        }
        return enviar(sesion, partes[0], ruta, MediaType.APPLICATION_JSON, "{}").codigo;
    }

    private MockHttpSession entraUno(String rol, String campana) {
        return primeraEntrada(crear(rol, campana));
    }

    private Respuesta crear(String rol, String... campanas) {
        return pedir(gary, "POST", "/api/usuarios", new TreeMap<>(Map.of(
                "usuario", "u" + UUID.randomUUID().toString().substring(0, 12), "nombre", "Persona de Prueba", "rol", rol,
                "campanas", List.of(campanas))));
    }

    private MockHttpSession primeraEntrada(Respuesta creado) {
        MockHttpSession sesion = new MockHttpSession();
        String temporal = creado.leer("$.claveTemporal");
        entrar(creado.leer("$.usuario.usuario"), temporal, sesion);
        assertThat(cambiarClave(sesion, temporal, CLAVE).codigo).isEqualTo(200);
        return sesion;
    }

    private Respuesta entrar(String usuario, String clave, MockHttpSession sesion) {
        return pedir(sesion, "POST", "/api/sesion", Map.of("usuario", usuario, "clave", clave));
    }

    private Respuesta cambiarClave(MockHttpSession sesion, String actual, String nueva) {
        return pedir(sesion, "PUT", "/api/sesion/clave", Map.of("actual", actual, "nueva", nueva));
    }

    private void activar(String id, boolean si) {
        assertThat(pedir(gary, "PUT", "/api/usuarios/" + id + "/activo", Map.of("activo", si)).codigo).isEqualTo(200);
    }

    private Respuesta subir(MockHttpSession sesion, String campana, String lider, String recibidoPor) {
        return enviar(sesion, "POST", "/api/campanas/" + campana + "/lideres/" + lider + "/documentos?nombre=a.pdf&recibidoPor="
                + recibidoPor, MediaType.APPLICATION_OCTET_STREAM, "%PDF-prueba");
    }

    private Respuesta pedir(MockHttpSession sesion, String metodo, String ruta, Object datos) {
        return enviar(sesion, metodo, ruta, MediaType.APPLICATION_JSON, datos == null ? "" : json.writeValueAsString(datos));
    }

    private Respuesta enviar(MockHttpSession sesion, String metodo, String ruta, MediaType tipo, String cuerpo) {
        MockHttpServletRequestBuilder pedido = MockMvcRequestBuilders.request(HttpMethod.valueOf(metodo), ruta)
                .session(sesion).with(SecurityMockMvcRequestPostProcessors.csrf()).contentType(tipo).content(cuerpo);
        try {
            MockHttpServletResponse respuesta = http.perform(pedido).andReturn().getResponse();
            return new Respuesta(respuesta.getStatus(), respuesta.getContentAsString(java.nio.charset.StandardCharsets.UTF_8));
        } catch (Exception error) {
            throw new IllegalStateException(ruta, error);
        }
    }

    private record Respuesta(int codigo, String cuerpo) {

        <T> T leer(String que) {
            return JsonPath.read(cuerpo, que);
        }
    }
}
