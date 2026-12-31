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
import org.springframework.context.annotation.Import;
import org.springframework.http.MediaType;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.springframework.test.web.servlet.assertj.MockMvcTester;
import org.springframework.test.web.servlet.assertj.MvcTestResult;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;
import org.testcontainers.postgresql.PostgreSQLContainer;

import com.jayway.jsonpath.JsonPath;

/** Subir, ver, leer y retirar documentos, con PostgreSQL y una carpeta de verdad. */
@SpringBootTest
@AutoConfigureMockMvc
@Import(EntraElAdministrador.class)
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

    @Test
    void loQueSeLeeDeUnDocumentoQuedaEnLaCampanaConSuExplicacion() throws Exception {
        String id = leer(subir(marta, "lunes.pdf", "%PDF-l1", "2026-12-20"), "$.id");

        MvcTestResult lectura = registrarLectura(id, false,
                renglon("LISTO", "1.900.000.101", "Ana Prueba", null, 1),
                renglon("DUDOSO", "1900000102", "Beto Prueba", null, 2),
                renglon("MAL_ESCRITO", "190000010", "Caro Prueba", null, 3),
                // Dice estar listo y no tiene forma de cédula: no se cuela.
                renglon("LISTO", "3000000001", "Dina Prueba", null, 4));

        assertThat(lectura).hasStatus(201);
        assertThat(cuerpo(lectura)).contains(
                "\"confirmados\":1", "\"porRevisar\":2", "\"malEscritos\":1",
                "\"estado\":\"LEIDO\"", "Se guardaron 4 registros.");
        String apoyos = cuerpo(ver("/apoyos"));
        assertThat(JsonPath.<List<String>>read(apoyos, "$[*].estado"))
                .containsExactly("CONFIRMADO", "POR_REVISAR", "MAL_ESCRITA", "POR_REVISAR");
        assertThat(JsonPath.<List<String>>read(apoyos, "$[*].documentoId")).containsOnly(id);
        assertThat(JsonPath.<String>read(apoyos, "$[0].procedencia.entregadoEl")).isEqualTo("2026-12-20");
        assertThat(JsonPath.<String>read(apoyos, "$[1].advertencia")).contains("dos lecturas distintas");
        assertThat(JsonPath.<String>read(apoyos, "$[2].advertencia"))
                .contains("mal escrita en la hoja", "190000010 tiene 9 dígitos");
        assertThat(JsonPath.<String>read(cuerpo(ver("/explicacion")), "$.resumen")).isEqualTo(
                "Se entregaron 4 y cuentan 1. No cuentan 3: 2 por revisar, 1 con la cédula mal escrita en la hoja.");
    }

    @Test
    void unaCedulaMalEscritaSeCorrigeYNoOlvidaComoEstaba() throws Exception {
        String id = leer(subir(marta, "a.pdf", "%PDF-l2", null), "$.id");
        registrarLectura(id, false, renglon("DUDOSO", "190000010", "Ana Prueba", null, 1));
        String apoyo = JsonPath.read(cuerpo(ver("/apoyos")), "$[0].id");

        assertThat(enviar("/apoyos/" + apoyo + "/mal-escrita", "{\"cedula\":\"1900000101\"}")).hasStatus(400);
        assertThat(enviar("/apoyos/" + apoyo + "/mal-escrita", "{}")).hasStatusOk();
        assertThat(enviar("/apoyos/" + apoyo + "/mal-escrita", "{}")).hasStatus(409);

        MvcTestResult corregido = enviar(
                "/apoyos/" + apoyo + "/confirmacion", "{\"cedula\":\"1900000101\",\"nombre\":\"Ana Prueba\"}");
        assertThat(corregido).hasStatusOk();
        assertThat(cuerpo(corregido)).contains("\"estado\":\"CONFIRMADO\"", "\"cedulaMalEscrita\":\"190000010\"");
    }

    @Test
    void unDocumentoSeLeeUnaSolaVez() throws Exception {
        String original = leer(subir(marta, "a.pdf", "%PDF-l3", null), "$.id");
        String copia = leer(subir(marta, "b.pdf", "%PDF-l3", null), "$.id");
        String ana = renglon("LISTO", "1900000101", "Ana Prueba", null, 1);

        assertThat(registrarLectura(copia, false, ana)).hasStatus(409);
        assertThat(registrarLectura(original, false, ana)).hasStatus(201);
        assertThat(registrarLectura(original, false, ana)).hasStatus(409);
        assertThat(registrarLectura(copia, false, ana)).hasStatus(409);
        assertThat(JsonPath.<List<String>>read(cuerpo(ver("/apoyos")), "$[*].id")).hasSize(1);
    }

    @Test
    void losSublideresDeLasHojasSeReconocenYSoloSeCreanSiSePide() throws Exception {
        String sara = leer(enviar("/lideres",
                "{\"nombre\":\"Sara Peña\",\"liderPadreId\":\"" + marta + "\"}"), "$.id");
        String id = leer(subir(marta, "a.pdf", "%PDF-l4", null), "$.id");
        String[] renglones = {
                renglon("LISTO", "1900000101", "Ana Prueba", "SARA  PENA", 1),
                renglon("LISTO", "1900000102", "Beto Prueba", "Luis Nuevo", 2),
                renglon("LISTO", "1900000103", "Caro Prueba", "Marta Prueba", 3)};

        MvcTestResult faltan = registrarLectura(id, false, renglones);
        assertThat(faltan).hasStatus(409);
        assertThat(cuerpo(faltan)).contains("Luis Nuevo").doesNotContain("SARA");
        assertThat(JsonPath.<List<?>>read(cuerpo(ver("/apoyos")), "$")).isEmpty();
        assertThat(listar("")).containsExactly("POR_LEER");

        MvcTestResult creados = registrarLectura(id, true, renglones);
        assertThat(JsonPath.<List<String>>read(cuerpo(creados), "$.sublideresCreados")).containsExactly("Luis Nuevo");
        String apoyos = cuerpo(ver("/apoyos"));
        assertThat(JsonPath.<List<String>>read(apoyos, "$[*].entregadoPor"))
                .containsExactly("Sara Peña", "Luis Nuevo", "Marta Prueba");
        assertThat(JsonPath.<String>read(apoyos, "$[0].liderId")).isEqualTo(sara);
    }

    @Test
    void alRetirarUnDocumentoLeidoSusRegistrosDejanDeContarYDicenPorQue() throws Exception {
        String deMarta = leer(subir(marta, "a.pdf", "%PDF-l5", "2026-12-20"), "$.id");
        String deJulio = leer(subir(julio, "a.pdf", "%PDF-l5", "2026-12-21"), "$.id");
        String ana = renglon("LISTO", "1900000101", "Ana Prueba", null, 1);
        registrarLectura(deMarta, false, ana);
        registrarLectura(deJulio, false, ana);
        assertThat(situaciones()).containsExactly("REPETIDO_PRIMERO", "REPETIDO_DESPUES");

        assertThat(retirar(deMarta, "Era de Julio")).hasStatusOk();

        assertThat(situaciones()).containsExactly("DESCARTADO", "SIN_VALIDAR");
        assertThat(JsonPath.<String>read(cuerpo(ver("/apoyos")), "$[0].advertencia"))
                .contains("se retiró el documento (Era de Julio)");
        assertThat(registrarLectura(deMarta, false, ana)).hasStatus(409);
    }

    @Test
    void dosFotosConElMismoNombreNoSeConfundenAlBuscarHojasRepetidas() throws Exception {
        String[] hoja = {
                renglon("LISTO", "1900000101", "Ana Prueba", null, 1),
                renglon("LISTO", "1900000102", "Beto Prueba", null, 2),
                renglon("LISTO", "1900000103", "Caro Prueba", null, 3)};
        for (String contenido : List.of("%PDF-l6", "%PDF-otra foto de la misma hoja")) {
            registrarLectura(leer(subir(marta, "foto.pdf", contenido, "2026-12-20"), "$.id"), false, hoja);
        }

        assertThat(JsonPath.<String>read(cuerpo(ver("/explicacion")), "$.resumen"))
                .isEqualTo("Se entregaron 6 y cuentan 3. No cuentan 3: 3 de 1 hoja repetida.");
    }

    @Test
    void laExplicacionNombraElArchivoQueNoSeLeyoPorSerIdentico() throws Exception {
        String lunes = leer(subir(marta, "lunes.pdf", "%PDF-m1", "2026-12-20"), "$.id");
        subir(marta, "martes.pdf", "%PDF-m1", "2026-12-21");
        registrarLectura(lunes, false,
                renglon("LISTO", "1900000101", "Ana Prueba", null, 1),
                renglon("LISTO", "1900000102", "Beto Prueba", null, 2));

        String deMarta = cuerpo(ver("/explicacion?liderId=" + marta));
        assertThat(JsonPath.<List<String>>read(deMarta, "$.archivosRepetidos")).containsExactly(
                "Marta Prueba: el archivo del 21/12/2026 (martes.pdf) es idéntico al del 20/12/2026 (lunes.pdf), "
                        + "así que no se leyó otra vez. Traía los mismos 2 registros.");
        assertThat(JsonPath.<String>read(deMarta, "$.resumen")).isEqualTo(
                "Se entregaron 2 y cuentan 2. No hubo que restar ninguno. "
                        + "Además, 1 archivo no se leyó porque es idéntico a uno que ya se había entregado.");
        assertThat(JsonPath.<List<String>>read(cuerpo(ver("/explicacion?liderId=" + julio)), "$.archivosRepetidos"))
                .isEmpty();
    }

    @Test
    void unRepetidoSinCedulaNoSeRevisaDosVeces() throws Exception {
        String lunes = leer(subir(marta, "lunes.pdf", "%PDF-l8", "2026-12-20"), "$.id");
        String martes = leer(subir(marta, "martes.pdf", "%PDF-l9", "2026-12-21"), "$.id");
        registrarLectura(lunes, false,
                renglon("LISTO", "1900000101", "Ana Prueba", null, 1), renglon("DUDOSO", "", "Beto Prueba", null, 2));

        MvcTestResult lectura = registrarLectura(martes, false,
                renglon("REPETIDO", "1900000101", "Ana Prueba", null, 1),
                renglon("REPETIDO", "", "Beto Prueba", null, 2));

        assertThat(cuerpo(lectura)).contains("\"confirmados\":1", "\"porRevisar\":0", "\"descartados\":1");
        assertThat(situaciones()).containsExactly("SIN_VALIDAR", "POR_REVISAR", "DUPLICADO_PROPIO", "DESCARTADO");
        assertThat(JsonPath.<String>read(cuerpo(ver("/apoyos")), "$[3].advertencia"))
                .contains("el mismo renglón ya venía en una hoja anterior");
    }

    @Test
    void unaCampanaNoRegistraLecturasEnDocumentosDeOtra() throws Exception {
        String ajeno = leer(subir(marta, "a.pdf", "%PDF-l7", null), "$.id");
        campana = crearCampana();

        assertThat(registrarLectura(ajeno, false, renglon("LISTO", "1900000101", "Ana Prueba", null, 1)))
                .hasStatus(404);
    }

    @Test
    void siElSubliderDeLaHojaSePareceAUnoInscritoNoLoCreaYPregunta() throws Exception {
        crearLider("Sara Milena Prueba");
        String documento = leer(subir(marta, "a.pdf", "%PDF-l8", null), "$.id");
        String renglon = renglon("LISTO", "1900000101", "Ana Prueba", "Sara Prueba", 1);

        MvcTestResult lectura = registrarLectura(documento, true, renglon);
        assertThat(lectura).hasStatus(409);
        assertThat(cuerpo(lectura)).contains("Sara Milena Prueba (L-");

        // Era otra: se crea a propósito, y la misma lectura ya entra.
        enviar("/lideres", "{\"nombre\":\"Sara Prueba\",\"liderPadreId\":\"" + marta + "\",\"esOtraPersona\":true}");
        assertThat(registrarLectura(documento, true, renglon)).hasStatus(201);
    }

    @Test
    void guardaQuienRecibioElListado() throws Exception {
        MvcTestResult subido = http.post().uri(ruta("/lideres/" + marta + "/documentos"), campana)
                .queryParam("nombre", "a.pdf").queryParam("recibidoPor", " Asistente  de Prueba ")
                .contentType(MediaType.APPLICATION_OCTET_STREAM).content("%PDF-r1").exchange();

        assertThat(leer(subido, "$.recibidoPor")).isEqualTo("Asistente de Prueba");
        assertThat(cuerpo(ver("/lideres/directorio?nombre=marta"))).contains("Ha entregado 1 documento; el último, el ");
    }

    private static String renglon(String resultado, String cedula, String nombre, String sublider, int renglon) {
        return """
                {"resultado":"%s","cedula":"%s","nombre":"%s","sublider":%s,"hoja":1,"renglon":%d,\
                "motivo":"dos lecturas distintas"}"""
                .formatted(resultado, cedula, nombre, sublider == null ? "null" : "\"" + sublider + "\"", renglon);
    }

    private MvcTestResult registrarLectura(String documento, boolean crearSublideres, String... renglones) {
        return enviar("/documentos/" + documento + "/lectura?crearSublideres=" + crearSublideres,
                "{\"renglones\":[" + String.join(",", renglones) + "]}");
    }

    private MvcTestResult enviar(String resto, String json) {
        return http.post().uri(ruta(resto), campana)
                .contentType(MediaType.APPLICATION_JSON).content(json).exchange();
    }

    private MvcTestResult ver(String resto) {
        return http.get().uri(ruta(resto), campana).exchange();
    }

    private List<String> situaciones() throws Exception {
        return JsonPath.read(cuerpo(ver("/apoyos")), "$[*].situacion");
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
