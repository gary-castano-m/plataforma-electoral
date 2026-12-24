package co.plataformaelectoral.infraestructura;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.util.Map;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;
import java.util.stream.IntStream;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.testcontainers.service.connection.ServiceConnection;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.http.HttpMethod;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.test.web.servlet.assertj.MockMvcTester;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;
import org.testcontainers.postgresql.PostgreSQLContainer;

import com.jayway.jsonpath.JsonPath;

import tools.jackson.databind.json.JsonMapper;

/** Todo el recorrido, de la petición HTTP a un PostgreSQL de verdad. Cada prueba crea sus propias campañas. */
@SpringBootTest
@AutoConfigureMockMvc
@Testcontainers
class ApiTest {

    @Container
    @ServiceConnection
    static final PostgreSQLContainer BASE = new PostgreSQLContainer("postgres:18");

    private static final String CEDULA = "1900000101";

    @Autowired
    MockMvcTester http;

    @Autowired
    JsonMapper json;

    @Autowired
    JdbcClient jdbc;

    private String campana;
    private String marta;
    private String julio;

    @BeforeEach
    void unaCampanaConDosLideres() {
        campana = crearCampana("Campaña A");
        marta = crearLider(campana, "Marta Prueba");
        julio = crearLider(campana, "Julio Prueba");
    }

    @Test
    void lideresYSublideres() {
        String sublider = crear("/lideres", Map.of("nombre", "Sara Prueba", "liderPadreId", marta));

        assertThat(get("/lideres").cuerpo()).contains("\"esSublider\":true");
        // Un sublíder no tiene sublíderes.
        assertThat(post("/lideres", Map.of("nombre", "Otro", "liderPadreId", sublider)).codigo()).isEqualTo(409);
        assertThat(post("/lideres", Map.of("nombre", " ")).codigo()).isEqualTo(400);
    }

    @Test
    void unLiderNoRepiteLaMismaCedula() {
        assertThat(apoyo(marta, CEDULA, "DIGITACION").codigo()).isEqualTo(201);
        assertThat(apoyo(marta, "1.900.000.101", "DIGITACION").codigo()).isEqualTo(409);
    }

    @Test
    void siDosLideresTraenALaMismaPersonaCuentaParaElPrimero() {
        apoyo(marta, CEDULA, "DIGITACION");
        apoyo(julio, CEDULA, "DIGITACION");
        apoyo(julio, "1900000102", "DIGITACION");

        Respuesta resumen = get("/resumen");
        assertThat(conteos(resumen, marta)).isEqualTo("cuentan=1 repetidos=0 porRevisar=0 descartados=0");
        assertThat(conteos(resumen, julio)).isEqualTo("cuentan=1 repetidos=1 porRevisar=0 descartados=0");
        assertThat(get("/apoyos?liderId=" + julio).<Object>leer("$[*].repetido").toString()).isEqualTo("[true,false]");
    }

    @Test
    void loQueVieneDeFotoCuentaSoloCuandoUnaPersonaLoConfirma() {
        String id = apoyo(marta, "7900000101", "FOTO").leer("$.id");
        assertThat(conteos(get("/resumen"), marta)).isEqualTo("cuentan=0 repetidos=0 porRevisar=1 descartados=0");

        Respuesta confirmado = post("/apoyos/" + id + "/confirmacion", Map.of("cedula", CEDULA, "nombre", "Ana Prueba"));

        assertThat(confirmado.codigo()).isEqualTo(200);
        assertThat(confirmado.<String>leer("$.cedulaLeida")).isEqualTo("7900000101");
        assertThat(conteos(get("/resumen"), marta)).isEqualTo("cuentan=1 repetidos=0 porRevisar=0 descartados=0");
        // Ya se revisó: no se descarta después.
        assertThat(post("/apoyos/" + id + "/descarte", Map.of()).codigo()).isEqualTo(409);
    }

    @Test
    void siDosPersonasRevisanALaVezSoloUnaGana() {
        String id = apoyo(marta, CEDULA, "FOTO").leer("$.id");

        var respuestas = IntStream.range(0, 8)
                .mapToObj(i -> CompletableFuture.supplyAsync(() ->
                        post("/apoyos/" + id + "/confirmacion", Map.of("cedula", CEDULA, "nombre", "Ana")).codigo()))
                .toList();

        assertThat(respuestas.stream().map(CompletableFuture::join)).filteredOn(c -> c == 200).hasSize(1);
        assertThat(respuestas.stream().map(CompletableFuture::join)).filteredOn(c -> c == 409).hasSize(7);
    }

    @Test
    void unaCampanaNoVeNiTocaLoDeOtra() {
        String idApoyo = apoyo(marta, CEDULA, "FOTO").leer("$.id");
        String liderDeA = marta;

        campana = crearCampana("Campaña B");

        assertThat(get("/lideres").cuerpo()).isEqualTo("[]");
        assertThat(get("/apoyos").cuerpo()).isEqualTo("[]");
        assertThat(get("/resumen").cuerpo()).isEqualTo("[]");
        assertThat(apoyo(liderDeA, CEDULA, "DIGITACION").codigo()).isEqualTo(404);
        assertThat(post("/lideres", Map.of("nombre", "Sub", "liderPadreId", liderDeA)).codigo()).isEqualTo(404);
        assertThat(post("/apoyos/" + idApoyo + "/confirmacion", Map.of("cedula", CEDULA, "nombre", "Ana")).codigo())
                .isEqualTo(404);
        assertThat(post("/apoyos/" + idApoyo + "/descarte", Map.of()).codigo()).isEqualTo(404);
    }

    @Test
    void laMismaPersonaPuedeApoyarADosCampanasSinSerRepetida() {
        apoyo(marta, CEDULA, "DIGITACION");

        campana = crearCampana("Campaña B");
        String liderDeB = crearLider(campana, "Lina Prueba");
        apoyo(liderDeB, CEDULA, "DIGITACION");

        assertThat(conteos(get("/resumen"), liderDeB)).isEqualTo("cuentan=1 repetidos=0 porRevisar=0 descartados=0");
    }

    @Test
    void laBaseRechazaUnApoyoCuyoLiderEsDeOtraCampanaAunqueElCodigoFalle() {
        UUID otra = UUID.fromString(crearCampana("Campaña B"));

        assertThatThrownBy(() -> jdbc.sql("""
                insert into apoyo (id, campana_id, lider_id, cedula_leida, nombre_leido, origen, estado, creado_en)
                values (gen_random_uuid(), ?, ?, '', '', 'FOTO', 'POR_REVISAR', now())
                """).params(otra, UUID.fromString(marta)).update())
                .isInstanceOf(DataIntegrityViolationException.class);
    }

    @Test
    void unaCampanaSuspendidaSeConsultaPeroNoRecibeDatosYUnaCerradaNoSeAbre() {
        assertThat(estado("SUSPENDIDA")).isEqualTo(200);
        assertThat(apoyo(marta, CEDULA, "DIGITACION").codigo()).isEqualTo(409);
        assertThat(get("/resumen").codigo()).isEqualTo(200);

        assertThat(estado("ACTIVA")).isEqualTo(200);
        assertThat(apoyo(marta, CEDULA, "DIGITACION").codigo()).isEqualTo(201);

        assertThat(estado("CERRADA")).isEqualTo(200);
        assertThat(estado("ACTIVA")).isEqualTo(409);
    }

    @Test
    void losDatosMalosSonError400YElMensajeNoRepiteLaCedula() {
        Respuesta mala = apoyo(marta, "3000000003", "DIGITACION");
        assertThat(mala.codigo()).isEqualTo(400);
        assertThat(mala.cuerpo()).contains("de 6 a 8 dígitos").doesNotContain("3000000003");

        assertThat(apoyo(marta, CEDULA, "PALOMA").codigo()).isEqualTo(400);
        assertThat(get("/apoyos?tamano=100000").codigo()).isEqualTo(400);
    }

    // --- Ayudas para que las pruebas se lean como frases ---

    private record Respuesta(int codigo, String cuerpo) {

        <T> T leer(String ruta) {
            return JsonPath.read(cuerpo, ruta);
        }
    }

    private String crearCampana(String nombre) {
        return pedir(HttpMethod.POST, "/api/campanas", Map.of("nombre", nombre)).leer("$.id");
    }

    private String crearLider(String campanaId, String nombre) {
        return pedir(HttpMethod.POST, "/api/campanas/" + campanaId + "/lideres", Map.of("nombre", nombre)).leer("$.id");
    }

    private String crear(String ruta, Object datos) {
        return post(ruta, datos).leer("$.id");
    }

    private Respuesta apoyo(String lider, String cedula, String origen) {
        return post("/apoyos", Map.of("liderId", lider, "cedula", cedula, "nombre", "Ana Prueba", "origen", origen));
    }

    private int estado(String nuevo) {
        return pedir(HttpMethod.PUT, "/api/campanas/" + campana + "/estado", Map.of("estado", nuevo)).codigo();
    }

    private Respuesta post(String ruta, Object datos) {
        return pedir(HttpMethod.POST, "/api/campanas/" + campana + ruta, datos);
    }

    private Respuesta get(String ruta) {
        return pedir(HttpMethod.GET, "/api/campanas/" + campana + ruta, null);
    }

    private Respuesta pedir(HttpMethod metodo, String ruta, Object datos) {
        var peticion = http.method(metodo).uri(ruta);
        if (datos != null) {
            peticion = peticion.contentType(MediaType.APPLICATION_JSON).content(json.writeValueAsString(datos));
        }
        var respuesta = peticion.exchange().getResponse();
        return new Respuesta(respuesta.getStatus(),
                new String(respuesta.getContentAsByteArray(), java.nio.charset.StandardCharsets.UTF_8));
    }

    private static String conteos(Respuesta resumen, String lider) {
        Map<String, Object> fila = resumen.<java.util.List<Map<String, Object>>>leer(
                "$[?(@.liderId == '" + lider + "')]").getFirst();
        return "cuentan=%s repetidos=%s porRevisar=%s descartados=%s".formatted(
                fila.get("cuentan"), fila.get("repetidos"), fila.get("porRevisar"), fila.get("descartados"));
    }
}
