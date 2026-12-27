package co.plataformaelectoral.infraestructura;

import static org.assertj.core.api.Assertions.assertThat;

import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.stream.Stream;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.testcontainers.service.connection.ServiceConnection;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.MediaType;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.springframework.test.web.servlet.assertj.MockMvcTester;
import org.springframework.test.web.servlet.assertj.MvcTestResult;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;
import org.testcontainers.postgresql.PostgreSQLContainer;

import com.jayway.jsonpath.JsonPath;

/** Subir, ver y retirar documentos, con PostgreSQL y una carpeta de verdad. */
@SpringBootTest
@AutoConfigureMockMvc
@Testcontainers
class DocumentosApiTest {

    @Container
    @ServiceConnection
    static final PostgreSQLContainer BASE = new PostgreSQLContainer("postgres:18");

    @TempDir
    static Path carpeta;

    @DynamicPropertySource
    static void propiedades(DynamicPropertyRegistry registro) {
        registro.add("plataforma.documentos.carpeta", () -> carpeta.toString());
    }

    @Autowired
    MockMvcTester http;

    private String campana;
    private String marta;
    private String julio;

    @BeforeEach
    void unaCampanaConDosLideres() throws Exception {
        campana = crearCampana();
        marta = crearLider("Marta Prueba");
        julio = crearLider("Julio Prueba");
    }

    @Test
    void loQueSeSubeSePuedeVolverAAbrir() throws Exception {
        String id = leer(subir(marta, "lista de niños.pdf", "%PDF-uno", "2026-12-20"), "$.id");

        assertThat(listar("")).isEqualTo(List.of("POR_LEER"));
        MvcTestResult archivo = http.get().uri(ruta("/documentos/{id}/archivo"), campana, id).exchange();
        assertThat(archivo).hasStatusOk().hasContentType(MediaType.APPLICATION_PDF);
        assertThat(archivo.getResponse().getContentAsString()).isEqualTo("%PDF-uno");
        assertThat(archivo.getResponse().getHeader("Content-Disposition")).startsWith("inline");
        assertThat(archivo.getResponse().getHeader("X-Content-Type-Options")).isEqualTo("nosniff");
    }

    @Test
    void elMismoArchivoDelMismoLiderQuedaComoRepetidoYNoSeGuardaDosVeces() throws Exception {
        subir(marta, "lunes.pdf", "%PDF-dos", "2026-12-20");
        MvcTestResult copia = subir(marta, "martes.pdf", "%PDF-dos", "2026-12-21");

        assertThat(JsonPath.<String>read(cuerpo(copia), "$.estado")).isEqualTo("REPETIDO");
        assertThat(JsonPath.<String>read(cuerpo(copia), "$.explicacion")).contains("Marta Prueba", "20/12/2026");
        try (Stream<Path> guardados = Files.list(carpeta.resolve(campana))) {
            assertThat(guardados).hasSize(1);
        }
        // Si lo entrega otro líder sí se lee: el semáforo tiene que saber que los dos lo trajeron.
        assertThat(JsonPath.<String>read(cuerpo(subir(julio, "x.pdf", "%PDF-dos", null)), "$.estado"))
                .isEqualTo("POR_LEER");
    }

    @Test
    void siSeRetiraElOriginalLaCopiaDejaDeSerRepetida() throws Exception {
        String original = leer(subir(marta, "a.pdf", "%PDF-tres", "2026-12-20"), "$.id");
        subir(marta, "b.pdf", "%PDF-tres", "2026-12-21");
        assertThat(listar("?liderId=" + marta)).containsExactly("REPETIDO", "POR_LEER");

        assertThat(retirar(original, "")).hasStatus(400);
        assertThat(retirar(original, "Era de otro líder")).hasStatusOk();
        assertThat(retirar(original, "Era de otro líder")).hasStatus(409);

        assertThat(listar("?liderId=" + marta)).containsExactly("POR_LEER", "RETIRADO");
    }

    @Test
    void unaCampanaNoVeLosDocumentosDeOtra() throws Exception {
        String ajeno = leer(subir(marta, "a.pdf", "%PDF-cuatro", null), "$.id");
        String liderAjeno = marta;
        campana = crearCampana();

        assertThat(listar("")).isEmpty();
        assertThat(http.get().uri(ruta("/documentos/{id}/archivo"), campana, ajeno)).hasStatus(404);
        assertThat(retirar(ajeno, "motivo")).hasStatus(404);
        assertThat(subir(liderAjeno, "a.pdf", "%PDF-cuatro", null)).hasStatus(404);
    }

    @Test
    void loQueNoSePuedeLeerSeRechazaYNoDejaRastro() throws Exception {
        assertThat(subir(marta, "foto.heic", "algo", null)).hasStatus(400);
        assertThat(subir(marta, "a.pdf", "no es un pdf", null)).hasStatus(400);
        assertThat(listar("")).isEmpty();
    }

    @Test
    void unFormularioDeOtraPaginaNoPuedeSubirArchivos() {
        assertThat(http.post().uri(ruta("/lideres/{lider}/documentos?nombre=a.pdf"), campana, marta)
                .contentType(MediaType.TEXT_PLAIN).content("%PDF-")).hasStatus(415);
    }

    private static String ruta(String resto) {
        return "/api/campanas/{campana}" + resto;
    }

    private MvcTestResult subir(String lider, String nombre, String contenido, String entregadoEl) {
        var pedido = http.post().uri(ruta("/lideres/{lider}/documentos"), campana, lider)
                .contentType(MediaType.APPLICATION_OCTET_STREAM)
                .content(contenido.getBytes(StandardCharsets.UTF_8))
                .queryParam("nombre", nombre);
        return (entregadoEl == null ? pedido : pedido.queryParam("entregadoEl", entregadoEl)).exchange();
    }

    private MvcTestResult retirar(String id, String motivo) {
        return http.post().uri(ruta("/documentos/{id}/retiro"), campana, id)
                .contentType(MediaType.APPLICATION_JSON).content("{\"motivo\":\"" + motivo + "\"}").exchange();
    }

    private List<String> listar(String filtro) throws Exception {
        return JsonPath.read(cuerpo(http.get().uri(ruta("/documentos" + filtro), campana).exchange()), "$[*].estado");
    }

    private String crearCampana() throws Exception {
        return leer(http.post().uri("/api/campanas").contentType(MediaType.APPLICATION_JSON)
                .content("{\"nombre\":\"Campaña\"}").exchange(), "$.id");
    }

    private String crearLider(String nombre) throws Exception {
        return leer(http.post().uri(ruta("/lideres"), campana).contentType(MediaType.APPLICATION_JSON)
                .content("{\"nombre\":\"" + nombre + "\"}").exchange(), "$.id");
    }

    private static String leer(MvcTestResult respuesta, String que) throws Exception {
        assertThat(respuesta).hasStatus(201);
        return JsonPath.read(cuerpo(respuesta), que);
    }

    private static String cuerpo(MvcTestResult respuesta) throws Exception {
        return respuesta.getResponse().getContentAsString(StandardCharsets.UTF_8);
    }
}
