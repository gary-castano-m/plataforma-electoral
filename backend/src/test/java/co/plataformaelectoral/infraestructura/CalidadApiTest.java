package co.plataformaelectoral.infraestructura;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.testcontainers.service.connection.ServiceConnection;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.context.annotation.Import;
import org.springframework.http.HttpMethod;
import org.springframework.http.MediaType;
import org.springframework.test.context.TestPropertySource;
import org.springframework.test.web.servlet.assertj.MockMvcTester;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;
import org.testcontainers.postgresql.PostgreSQLContainer;

import com.jayway.jsonpath.JsonPath;

import tools.jackson.databind.json.JsonMapper;

/** Calidad, zonas, "por reevaluar" y un listado para varias campañas. Con mínimo de 4 consultados, para no crear 30. */
@SpringBootTest
@AutoConfigureMockMvc
@Import(EntraElAdministrador.class)
@Testcontainers
@TestPropertySource(properties = {
        "plataforma.calidad.minimo-consultados=4", "plataforma.documentos.carpeta=target/documentos-de-calidad"})
class CalidadApiTest {

    @Container
    @ServiceConnection
    static final PostgreSQLContainer BASE = new PostgreSQLContainer("postgres:18");

    private static final String VIRGEN = "COLEGIO DE LA VIRGEN";
    private static final String NORTE = "COLEGIO DEL NORTE";

    @Autowired
    MockMvcTester http;

    @Autowired
    JsonMapper json;

    private String edil;
    private String gobernacion;
    private String marta;
    private String sara;

    @BeforeEach
    void dosCampanasQueNoCompiten() {
        edil = campana("EDIL", "De la Virgen");
        gobernacion = campana("GOBERNACION", null);
        marta = lider(edil, "Marta Prueba", null);
        sara = lider(edil, "Sara Ejemplo", marta);
        ubicar(edil, VIRGEN, "De la Virgen");
        ubicar(edil, NORTE, "Histórica y del Caribe Norte");
    }

    @Test
    void separaLaCalidadDelAprovechamiento() {
        digitar(edil, marta, "2026-12-21", 1, 2, 3, 4, 5, 6);
        votan(edil, "CARTAGENA", VIRGEN, 1, 2);
        votan(edil, "CARTAGENA", NORTE, 3);
        votan(edil, "TURBACO", "COLEGIO DE TURBACO", 4);
        noAparece(edil, 5);

        Respuesta m = medir(edil, "liderId=" + marta);
        // 4 de 5 aparecen. La sexta falta por consultar y se supone igual a las demás.
        assertThat(m.<Double>leer("$.calidad.porcentaje")).isEqualTo(80);
        assertThat(m.<Boolean>leer("$.estimada")).isTrue();

        // En el aprovechamiento solo entra lo comprobado: 2 de 6 votan en la localidad, y falta la sexta.
        String deMarta = "$[?(@.liderId=='" + marta + "')].propio.";
        Respuesta resumen = pedir(HttpMethod.GET, "/api/campanas/" + edil + "/resumen", null);
        assertThat(resumen.<List<Integer>>leer(deMarta + "validados.cantidad")).containsExactly(2);
        assertThat(resumen.<List<Integer>>leer(deMarta + "porComprobar.cantidad")).containsExactly(1);
    }

    @Test
    void loQueNoEsCulpaDelLiderNoLeBajaLaCalidad() {
        String julio = lider(edil, "Julio Muestra", null);
        digitar(edil, julio, "2026-12-20", 11);
        digitar(edil, marta, "2026-12-21", 11, 12);
        // Otra vez la misma persona, y una duda de lectura nuestra.
        digitar(edil, marta, "2026-12-22", 12);
        assertThat(pedir(HttpMethod.POST, "/api/campanas/" + edil + "/apoyos", Map.of("liderId", marta, "cedula", "19x",
                "nombre", "Ana", "origen", "FOTO")).codigo).isEqualTo(201);
        votan(edil, "CARTAGENA", VIRGEN, 11, 12);
        // Julio la trajo primero y ya se consultó: no falta comprobarla, aunque vaya en amarillo y no en verde.
        assertThat(pedir(HttpMethod.GET, "/api/campanas/" + edil + "/resumen", null).<List<Integer>>leer(
                "$[?(@.liderId=='" + julio + "')].propio['repetidosPrimero','porComprobar'].cantidad")).containsExactly(1, 0);

        Respuesta m = medir(edil, "liderId=" + marta);
        assertThat(m.<Double>leer("$.calidad.porcentaje")).isEqualTo(100);
        assertThat(m.<Integer>leer("$.repetidosConOtros")).isEqualTo(1);
        // La zona dice cuántas personas son, y cuántos registros muestra el listado.
        assertThat(m.<List<Map<String, Object>>>leer("$.puestos")).singleElement().satisfies(p -> assertThat(p)
                .containsEntry("personas", 2).containsEntry("cuentan", 1).containsEntry("registros", 3)
                .containsEntry("localidad", "De la Virgen").containsEntry("segunLaLista", false));
    }

    @Test
    void elListadoSeFiltraPorZona() {
        digitar(edil, marta, "2026-12-21", 21, 22, 23, 24);
        digitar(edil, sara, "2026-12-21", 25);
        votan(edil, "CARTAGENA", VIRGEN, 21, 25);
        votan(edil, "CARTAGENA", NORTE, 22);
        votan(edil, "CARTAGENA", "COLEGIO QUE NADIE CONOCE", 23);

        String bolivar = "&departamento=BOLIVAR";
        assertThat(cedulas(edil, "liderId=" + marta + bolivar)).containsExactly(cedula(21), cedula(22), cedula(23));
        assertThat(cedulas(edil, "liderId=" + marta + "&conSublideres=true" + bolivar + "&municipio=CARTAGENA&localidad=De la Virgen"))
                .containsExactly(cedula(21), cedula(25));
        assertThat(cedulas(edil, "municipio=CARTAGENA&sinLocalidad=true" + bolivar)).containsExactly(cedula(23));
        assertThat(cedulas(edil, "municipio=CARTAGENA&puesto=" + NORTE + bolivar)).containsExactly(cedula(22));
        assertThat(cedulas(edil, "municipio=TURBACO" + bolivar)).isEmpty();
        assertThat(cedulas(edil, "departamento=SUCRE")).isEmpty();
    }

    @Test
    void sinConfirmarLaLocalidadUsaLaDeLaListaYLoDice() {
        digitar(edil, marta, "2026-12-21", 31, 32);
        votan(edil, "CARTAGENA", "COLEGIO NAVAL DE CRESPO", 31);
        votan(edil, "CARTAGENA", NORTE, 32);

        List<Map<String, Object>> puestos = medir(edil, "liderId=" + marta).leer("$.puestos");
        // La lista la escribe "LOC. 1 HISTORICA Y DEL CARIBE": es la misma, y sale con el nombre que dijo una persona.
        assertThat(puestos).extracting(p -> p.get("localidad")).containsOnly("Histórica y del Caribe Norte");
        assertThat(puestos).extracting(p -> p.get("segunLaLista")).containsExactlyInAnyOrder(true, false);
        assertThat(cedulas(edil, "departamento=BOLIVAR&municipio=CARTAGENA&localidad=Histórica y del Caribe Norte"))
                .containsExactly(cedula(31), cedula(32));
    }

    @Test
    void porReevaluarSoloSalePorCalidadYDiceSiMejora() {
        // Marta trae gente de otra parte; Sara, números que no existen.
        digitar(edil, marta, "2026-12-21", 41, 42, 43, 44);
        votan(edil, "TURBACO", "COLEGIO DE TURBACO", 41, 42, 43, 44);
        digitar(edil, sara, "2026-12-20", 45, 46);
        digitar(edil, sara, "2026-12-23", 47, 48);
        noAparece(edil, 45, 46, 47);
        assertThat(porReevaluar(edil).<List<Object>>leer("$")).isEmpty();
        votan(edil, "CARTAGENA", VIRGEN, 48);

        Respuesta r = porReevaluar(edil);
        assertThat(r.<List<String>>leer("$[*].liderId")).containsExactly(sara);
        assertThat(r.<Double>leer("$[0].calidad")).isEqualTo(25);
        assertThat(r.<String>leer("$[0].motivo")).contains("25 %, por debajo de 70 %",
                "En la entrega del 23/12/2026 mejoró: 50 %, y en la del 20/12/2026 fue 0 %");
    }

    @Test
    void unListadoSeLeeUnaVezYCadaCampanaDescuentaSegunSuTerritorio() {
        String documento = subir(edil, marta, "%PDF-reparto");
        leer(documento, renglon("LISTO", cedula(51), null), renglon("LISTO", cedula(52), "Sara Ejemplo"),
                renglon("MAL_ESCRITO", "190000050", null), renglon("REPETIDO", "19", null));
        votan(edil, "CARTAGENA", VIRGEN, 51);
        votan(edil, "TURBACO", "COLEGIO DE TURBACO", 52);

        assertThat(asignar(documento, gobernacion, false)).isEqualTo(204);
        assertThat(asignar(documento, gobernacion, false)).isEqualTo(409);

        // Lo ya consultado pasó también: aquí las dos cuentan. Y lo descartado se vuelve a mirar.
        assertThat(registros(edil, "situacion")).containsExactly("VALIDADO", "FUERA_DEL_TERRITORIO", "MAL_ESCRITA", "DESCARTADO");
        assertThat(registros(gobernacion, "situacion")).containsExactly("VALIDADO", "VALIDADO", "MAL_ESCRITA", "POR_REVISAR");
        assertThat(registros(gobernacion, "entregadoPor"))
                .containsExactly("Marta Prueba", "Sara Ejemplo", "Marta Prueba", "Marta Prueba");
        assertThat(this.<List<String>>lideres(edil, "$[*].codigo")).isEqualTo(lideres(gobernacion, "$[*].codigo"));
        List<String> padres = lideres(gobernacion, "$[?(@.nombre == 'Sara Ejemplo')].liderPadreId");
        assertThat(padres).isEqualTo(lideres(gobernacion, "$[?(@.nombre == 'Marta Prueba')].id"));
    }

    @Test
    void siSeAsignaAntesDeLeerLosRegistrosYLasConsultasPasanSolos() {
        String documento = subir(edil, marta, "%PDF-antes");
        assertThat(asignar(documento, gobernacion, false)).isEqualTo(204);
        leer(documento, renglon("LISTO", cedula(61), null), renglon("LISTO", cedula(62), null));
        assertThat(registros(gobernacion, "situacion")).containsExactly("SIN_VALIDAR", "SIN_VALIDAR");

        votan(edil, "TURBACO", "COLEGIO DE TURBACO", 61);
        assertThat(registros(edil, "situacion")).containsExactly("FUERA_DEL_TERRITORIO", "SIN_VALIDAR");
        assertThat(registros(gobernacion, "situacion")).containsExactly("VALIDADO", "SIN_VALIDAR");

        // Corregir lo que dice la hoja vale en las dos; descartar o retirar, solo donde se hace.
        String segundo = registros(edil, "id").get(1);
        assertThat(pedir(HttpMethod.POST, "/api/campanas/" + edil + "/apoyos/" + segundo + "/correccion",
                Map.of("cedula", cedula(63), "nombre", "Ana Corregida")).codigo).isEqualTo(200);
        assertThat(registros(gobernacion, "cedula")).containsExactly(cedula(61), cedula(63));
        assertThat(pedir(HttpMethod.POST, "/api/campanas/" + edil + "/documentos/" + documento + "/retiro",
                Map.of("motivo", "x")).codigo).isEqualTo(200);
        assertThat(registros(gobernacion, "estado")).containsExactly("CONFIRMADO", "CONFIRMADO");
    }

    @Test
    void noSeAsignaACampanasQueCompiten() {
        String rival = campana("EDIL", "Localidad De la Virgen");
        String sinCargo = pedir(HttpMethod.POST, "/api/campanas", Map.of("nombre", "Sin cargo")).leer("$.id");
        String rivalDeLaGobernacion = campana("GOBERNACION", null);
        String documento = subir(edil, marta, "%PDF-rivales");

        assertThat(asignar(documento, rival, true)).isEqualTo(409);
        assertThat(asignar(documento, sinCargo, true)).isEqualTo(409);
        assertThat(asignar(documento, edil, true)).isEqualTo(404);
        assertThat(asignar(documento, gobernacion, true)).isEqualTo(204);
        // Tampoco a una que compite con otra que ya lo tiene.
        assertThat(asignar(documento, rivalDeLaGobernacion, true)).isEqualTo(409);

        Map<String, String> estados = new HashMap<>();
        opciones(documento).forEach(o -> estados.put((String) o.get("campanaId"), (String) o.get("estado")));
        assertThat(estados).containsEntry(rival, "NO_SE_PUEDE").containsEntry(sinCargo, "NO_SE_PUEDE")
                .containsEntry(gobernacion, "ASIGNADO").containsEntry(rivalDeLaGobernacion, "NO_SE_PUEDE")
                .doesNotContainKey(edil);
    }

    @Test
    void siAllaHayAlguienParecidoPreguntaAntesDeInscribir() {
        lider(gobernacion, "Sara Ejemplo Muestra", null);
        String documento = subir(edil, marta, "%PDF-parecidos");
        assertThat(asignar(documento, gobernacion, false)).isEqualTo(204);
        // Sara solo aparece al leer. Aquí se lee sin problema, y allá queda esperando la respuesta.
        leer(documento, renglon("LISTO", cedula(71), "Sara Ejemplo"));
        assertThat(registros(gobernacion, "id")).isEmpty();
        assertThat(opciones(documento)).filteredOn(o -> o.get("campanaId").equals(gobernacion))
                .extracting(o -> o.get("estado")).containsExactly("FALTAN_REGISTROS");

        assertThat(asignar(documento, gobernacion, false)).isEqualTo(409);
        assertThat(asignar(documento, gobernacion, true)).isEqualTo(204);
        assertThat(registros(gobernacion, "entregadoPor")).containsExactly("Sara Ejemplo");
    }

    private String campana(String cargo, String localidad) {
        String id = pedir(HttpMethod.POST, "/api/campanas", Map.of("nombre", "Campaña")).leer("$.id");
        Map<String, String> datos = new HashMap<>(Map.of("cargo", cargo, "departamento", "Bolívar"));
        datos.put("municipio", "Cartagena");
        datos.put("localidad", localidad);
        assertThat(pedir(HttpMethod.PUT, "/api/campanas/" + id + "/territorio", datos).codigo).isEqualTo(200);
        return id;
    }

    private String lider(String campana, String nombre, String padre) {
        Map<String, String> datos = new HashMap<>(Map.of("nombre", nombre));
        datos.put("liderPadreId", padre);
        return pedir(HttpMethod.POST, "/api/campanas/" + campana + "/lideres", datos).leer("$.id");
    }

    private <T> T lideres(String campana, String que) {
        return pedir(HttpMethod.GET, "/api/campanas/" + campana + "/lideres", null).leer(que);
    }

    private static String cedula(int numero) {
        return String.valueOf(1900000000 + numero);
    }

    private void digitar(String campana, String lider, String dia, int... personas) {
        for (int persona : personas) {
            assertThat(pedir(HttpMethod.POST, "/api/campanas/" + campana + "/apoyos", Map.of("liderId", lider,
                    "cedula", cedula(persona), "nombre", "Ana Prueba", "origen", "DIGITACION", "entregadoEl", dia))
                    .codigo).isEqualTo(201);
        }
    }

    private void votan(String campana, String municipio, String puesto, int... personas) {
        for (int persona : personas) {
            validar(campana, Map.of("cedula", cedula(persona), "resultado", "EN_CENSO", "departamento", "BOLIVAR",
                    "municipio", municipio, "puesto", puesto));
        }
    }

    private void noAparece(String campana, int... personas) {
        for (int persona : personas) {
            validar(campana, Map.of("cedula", cedula(persona), "resultado", "FUERA_DEL_CENSO"));
        }
    }

    private void validar(String campana, Map<String, String> respuesta) {
        assertThat(pedir(HttpMethod.POST, "/api/campanas/" + campana + "/validacion", respuesta).codigo).isEqualTo(200);
    }

    private void ubicar(String campana, String puesto, String localidad) {
        assertThat(pedir(HttpMethod.PUT, "/api/campanas/" + campana + "/validacion/puestos",
                Map.of("municipio", "CARTAGENA", "puesto", puesto, "localidad", localidad)).codigo).isEqualTo(204);
    }

    private Respuesta medir(String campana, String filtro) {
        return pedir(HttpMethod.GET, "/api/campanas/" + campana + "/calidad?" + filtro, null);
    }

    private Respuesta porReevaluar(String campana) {
        return pedir(HttpMethod.GET, "/api/campanas/" + campana + "/por-reevaluar", null);
    }

    private List<String> cedulas(String campana, String filtro) {
        return pedir(HttpMethod.GET, "/api/campanas/" + campana + "/apoyos?" + filtro, null).leer("$[*].cedula");
    }

    private List<String> registros(String campana, String dato) {
        return pedir(HttpMethod.GET, "/api/campanas/" + campana + "/apoyos", null).leer("$[*]." + dato);
    }

    private String subir(String campana, String lider, String contenido) {
        var respuesta = http.post().uri("/api/campanas/" + campana + "/lideres/" + lider + "/documentos?nombre=lunes.pdf")
                .contentType(MediaType.APPLICATION_OCTET_STREAM).content(contenido).exchange().getResponse();
        return JsonPath.read(new String(respuesta.getContentAsByteArray(), java.nio.charset.StandardCharsets.UTF_8), "$.id");
    }

    private static Map<String, Object> renglon(String resultado, String cedula, String sublider) {
        Map<String, Object> renglon = new HashMap<>(Map.of("resultado", resultado, "cedula", cedula, "nombre", "Ana Prueba"));
        renglon.put("sublider", sublider);
        return renglon;
    }

    @SafeVarargs
    private void leer(String documento, Map<String, Object>... renglones) {
        assertThat(pedir(HttpMethod.POST, "/api/campanas/" + edil + "/documentos/" + documento + "/lectura",
                Map.of("renglones", new ArrayList<>(List.of(renglones)))).codigo).isEqualTo(201);
    }

    private int asignar(String documento, String destino, boolean esOtraPersona) {
        return pedir(HttpMethod.POST, "/api/campanas/" + edil + "/documentos/" + documento + "/campanas/" + destino,
                Map.of("autorizado", true, "esOtraPersona", esOtraPersona)).codigo;
    }

    private List<Map<String, Object>> opciones(String documento) {
        return pedir(HttpMethod.GET, "/api/campanas/" + edil + "/documentos/" + documento + "/campanas", null).leer("$");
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

    private record Respuesta(int codigo, String cuerpo) {

        <T> T leer(String que) {
            return JsonPath.read(cuerpo, que);
        }
    }
}
