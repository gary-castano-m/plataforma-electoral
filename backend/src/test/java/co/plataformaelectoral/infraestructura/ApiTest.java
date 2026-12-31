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
import org.springframework.context.annotation.Import;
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
@Import(EntraElAdministrador.class)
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

    @Autowired
    co.plataformaelectoral.aplicacion.puertos.Consultas consultas;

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
        crear("/lideres", Map.of("nombre", "Sara Prueba", "liderPadreId", marta));

        assertThat(get("/lideres").cuerpo()).contains("\"esSublider\":true");
        assertThat(post("/lideres", Map.of("nombre", " ")).codigo()).isEqualTo(400);
    }

    @Test
    void elCelularYElPuestoReportadoSeGuardanYSeCorrigen() {
        Respuesta foto = post("/apoyos", Map.of("liderId", marta, "cedula", CEDULA, "nombre", "Ana Prueba",
                "celular", "300 000 0001", "puestoReportado", "Colejio de Prueba", "origen", "FOTO"));
        assertThat(foto.<String>leer("$.celular")).isEqualTo("3000000001");

        post("/apoyos/" + foto.leer("$.id") + "/confirmacion",
                Map.of("cedula", CEDULA, "nombre", "Ana Prueba", "puestoReportado", "Colegio de Prueba"));

        assertThat(get("/apoyos").<String>leer("$[0].celular")).isEqualTo("3000000001");
        assertThat(get("/apoyos").<String>leer("$[0].puestoReportado")).isEqualTo("Colegio de Prueba");
    }

    @Test
    void unaHojaQueElMismoLiderEntregaDosVecesNoSumaYQuedaMarcada() {
        // El lunes Julio entrega 3 personas; el martes, 2 de esas mismas y una nueva.
        for (String cedula : java.util.List.of("1900000401", "1900000402", "1900000403")) {
            apoyo(julio, cedula, "ARCHIVO");
        }
        Respuesta duplicado = apoyo(julio, "1.900.000.401", "ARCHIVO");
        apoyo(julio, "1900000402", "ARCHIVO");
        apoyo(julio, "1900000404", "ARCHIVO");

        assertThat(duplicado.codigo()).isEqualTo(201);
        assertThat(duplicado.<String>leer("$.situacion")).isEqualTo("DUPLICADO_PROPIO");
        assertThat(duplicado.<String>leer("$.advertencia")).startsWith("Duplicado: Julio Prueba ya la había entregado el ");
        assertThat(duplicado.<String>leer("$.yaEstabaEn.entregadoEl")).isNotNull();
        // El primero no se entera: no es una persona que otro líder haya traído.
        assertThat(get("/apoyos").<String>leer("$[0].situacion")).isEqualTo("SIN_VALIDAR");
        Map<String, Object> fila = fila(get("/resumen"), julio);
        assertThat(JsonPath.<Integer>read(fila, "$.propio.entregados")).isEqualTo(6);
        assertThat(JsonPath.<Integer>read(fila, "$.propio.cuentan.cantidad")).isEqualTo(4);
        assertThat(JsonPath.<Integer>read(fila, "$.propio.duplicados.cantidad")).isEqualTo(2);
    }

    @Test
    void elDuplicadoPropioNoSeConfundeConElRepetidoDeOtroLider() {
        for (String lider : java.util.List.of(marta, marta, julio, julio, marta)) {
            apoyo(lider, CEDULA, "DIGITACION");
        }

        assertThat(get("/apoyos").<Object>leer("$[*].situacion").toString()).isEqualTo(
                "[\"REPETIDO_PRIMERO\",\"DUPLICADO_PROPIO\",\"REPETIDO_DESPUES\",\"DUPLICADO_PROPIO\",\"DUPLICADO_PROPIO\"]");
        assertThat(get("/apoyos").<Object>leer("$[0].otrosLideres").toString()).isEqualTo("[\"Julio Prueba\"]");
        assertThat(conteos(get("/resumen"), marta)).isEqualTo("1 cuentan: 0 sin validar, 1 primero, 0 después, 0 por revisar");
        assertThat(conteos(get("/resumen"), julio)).isEqualTo("0 cuentan: 0 sin validar, 0 primero, 1 después, 0 por revisar");
    }

    @Test
    void elEjemploDeJuanExplicaQueDosHojasVenianRepetidas() {
        // Lunes: 10 hojas de 15. Martes: 5 hojas de 15, y la 1 y la 2 son las hojas 3 y 4 del lunes.
        for (int hoja = 1; hoja <= 10; hoja++) {
            hoja(julio, "2026-12-21", "lunes.pdf", hoja, 1000 * hoja, 15);
        }
        hoja(julio, "2026-12-22", "martes.pdf", 1, 3000, 15);
        hoja(julio, "2026-12-22", "martes.pdf", 2, 4000, 15);
        for (int hoja = 3; hoja <= 5; hoja++) {
            hoja(julio, "2026-12-22", "martes.pdf", hoja, 20000 + 1000 * hoja, 15);
        }

        Respuesta explicacion = get("/explicacion?liderId=" + julio);

        assertThat(explicacion.<String>leer("$.resumen"))
                .isEqualTo("Se entregaron 225 y cuentan 195. No cuentan 30: 30 de 2 hojas repetidas.");
        assertThat(explicacion.<Object>leer("$.restas[*].motivo").toString()).isEqualTo("[\"HOJA_REPETIDA\"]");
        assertThat(explicacion.<String>leer("$.restas[0].detalle[0]")).isEqualTo("Julio Prueba: la hoja del 22/12/2026 "
                + "(martes.pdf, hoja 1) es la misma del 21/12/2026 (lunes.pdf, hoja 3). No se sumaron 15.");
        assertThat(get("/apoyos?situacion=DUPLICADO_PROPIO&tamano=200").<java.util.List<?>>leer("$")).hasSize(30);
        assertThat(get("/apoyos?situacion=DUPLICADO_PROPIO").<String>leer("$[0].advertencia")).isEqualTo(
                "Duplicado: Julio Prueba ya la había entregado el 21/12/2026 (lunes.pdf, hoja 3, renglón 1). No suma otra vez.");
    }

    @Test
    void laExplicacionSeparaCadaMotivoYLasCuentasCuadran() {
        String sara = crear("/lideres", Map.of("nombre", "Sara Prueba", "liderPadreId", julio));
        hoja(marta, "2026-12-20", "marta.pdf", 1, 1000, 2);
        hoja(julio, "2026-12-21", "lunes.pdf", 1, 1000, 10);
        // Una hoja nueva con un solo renglón que ya estaba: no es hoja repetida.
        hoja(julio, "2026-12-22", "martes.pdf", 1, 1009, 10);
        String foto = apoyo(julio, "borroso", "FOTO").leer("$.id");
        post("/apoyos/" + foto + "/descarte", Map.of("motivo", "Renglón tachado"));
        apoyo(julio, "borroso", "FOTO");
        hoja(sara, "2026-12-22", "sara.pdf", 1, 5000, 4);

        Respuesta e = get("/explicacion?liderId=" + julio);
        assertThat(e.<Integer>leer("$.entregados")).isEqualTo(22);
        assertThat(e.<Integer>leer("$.cuentan")).isEqualTo(17);
        assertThat(e.<Object>leer("$.restas[*].motivo").toString()).isEqualTo(
                "[\"REGISTRO_REPETIDO\",\"OTRO_LIDER_LO_ENTREGO_ANTES\",\"POR_REVISAR\",\"DESCARTADO\"]");
        assertThat(e.<Object>leer("$.restas[*].cantidad").toString()).isEqualTo("[1,2,1,1]");
        assertThat(e.<String>leer("$.restas[1].detalle[0]")).isEqualTo("Marta Prueba: 2");
        assertThat(e.<String>leer("$.restas[3].detalle[0]")).isEqualTo("Renglón tachado: 1");

        assertThat(get("/explicacion?conSublideres=true&liderId=" + julio).<Integer>leer("$.entregados")).isEqualTo(26);
        String grupo = crear("/grupos", Map.of("nombre", "Nueva Generación"));
        assertThat(get("/explicacion?grupoId=" + grupo).<String>leer("$.resumen"))
                .isEqualTo("Todavía no hay registros entregados.");
        put("/lideres/" + julio + "/grupo", Map.of("grupoId", grupo));
        assertThat(get("/explicacion?grupoId=" + grupo).<Integer>leer("$.cuentan")).isEqualTo(21);
        assertThat(get("/explicacion").<Integer>leer("$.entregados")).isEqualTo(28);
        campana = crearCampana("Campaña B");
        assertThat(get("/explicacion?liderId=" + julio).codigo()).isEqualTo(404);
    }

    @Test
    void elReporteTraeLosTotalesPorLiderYElMotivoDeCadaResta() {
        String sara = crear("/lideres", Map.of("nombre", "Sara Peña", "liderPadreId", julio));
        String grupo = crear("/grupos", Map.of("nombre", "Nueva Generación"));
        put("/lideres/" + julio + "/grupo", Map.of("grupoId", grupo));
        hoja(marta, "2026-12-20", "marta.pdf", 1, 1000, 2);
        hoja(julio, "2026-12-21", "lunes.pdf", 1, 1000, 10);
        hoja(julio, "2026-12-22", "martes.pdf", 1, 1002, 8);
        hoja(sara, "2026-12-22", "sara.pdf", 1, 5000, 4);

        String todo = textoDelReporte("");
        assertThat(todo).contains("Campaña A", "Toda la campaña", "Aprovechamiento real", "De 24 entregados, falta comprobar 14. Puede llegar hasta 58,3 %.");
        // El lector del PDF pega las columnas: se compara sin espacios.
        assertThat(todo.replace(" ", "")).contains(java.util.stream.Stream.of(
                "Nueva Generación Grupo|22|10|12|0|–|–|", "Julio Prueba|18|10|8|0|–|–|0",
                "Sara Peña|4|0|4|0|–|–|", "Marta Prueba|2|0|2|0|–|–|", "Total|24|10|14|0|–|–|")
                .map(renglon -> renglon.replaceAll("[ |]", "")).toList());
        assertThat(todo).contains("martes.pdf, hoja 1) es la misma del 21/12/2026 (lunes.pdf, hoja 1)", "Marta Prueba: 2");
        // Ni personas ni cédulas: un PDF se reenvía fácil.
        assertThat(todo).doesNotContain("Ana Prueba", "1900001", "eevaluar");

        assertThat(textoDelReporte("?liderId=" + julio)).contains("De 18 entregados, falta comprobar 8").doesNotContain("Sara Peña", "Por líder");
        assertThat(textoDelReporte("?conSublideres=true&liderId=" + julio))
                .contains("Julio Prueba y su gente", "De 22 entregados, falta comprobar 12", "Sara Peña").doesNotContain("Marta Prueba20");
        assertThat(textoDelReporte("?grupoId=" + grupo)).contains("Grupo Nueva Generación", "De 22 entregados, falta comprobar 12");
    }

    @Test
    void elDetalleDeUnLiderDiceElResultadoDeCadaRegistroSinNombrarALosOtros() {
        territorio("CONCEJO", "Cartagena", null);
        String sara = crear("/lideres", Map.of("nombre", "Sara Peña", "liderPadreId", julio));
        hoja(marta, "2026-12-20", "marta.pdf", 1, 7001, 1);
        hoja(julio, "2026-12-21", "lunes.pdf", 1, 7001, 6);
        hoja(marta, "2026-12-22", "marta-2.pdf", 1, 7006, 1);
        hoja(sara, "2026-12-22", "sara.pdf", 1, 7050, 1);
        hoja(julio, "2026-12-22", "martes.pdf", 2, 7005, 1);
        votaEn("1900007002", "BOLIVAR", "TURBACO");
        enCenso("1900007003");
        post("/validacion", Map.of("cedula", "1900007004", "resultado", "FUERA_DEL_CENSO"));
        String foto = apoyo(julio, "123456789", "FOTO").leer("$.id");
        post("/apoyos/" + foto + "/mal-escrita", Map.of("cedula", "123456789"));
        apoyo(julio, "borroso", "FOTO");

        String detalle = textoDelReporte("/lideres/" + julio + "/reporte", "");

        assertThat(detalle).contains("Julio Prueba", "Solo lo que entregó directamente", "no lo publiques ni lo reenvíes");
        String junto = detalle.replace(" ", "");
        assertThat(junto).contains("Votanenotraparte(1)", "Fueradelcenso(1)", "Cédulamalescrita(1)",
                "Repetidos,llegarondespués(1)", "Duplicadosdelmismolíder(1)", "Porrevisar(1)", "Pendientes:todavíanocuentan",
                // Los que cuentan van por puesto, y sin cédulas: por ellos nadie pregunta.
                "Cuentan,porpuestodevotación(3)", "CARTAGENA1Puestosinconsultar.FaltapreguntarlealaRegistraduríadóndevotan.2");
        assertThat(detalle).contains("1900007001", "Otro líder la había entregado antes.", "1900007002", "TURBACO",
                "1900007004", "1900007005", "Ya venía en la entrega del 21/12/2026", "123456789", "borroso");
        assertThat(detalle).doesNotContain("Marta", "marta", "Sara", "1900007050", "1900007003", "1900007006");
        // Quien vota en otra parte no le baja la calidad, y la medida es la misma de la pantalla.
        Respuesta medicion = get("/calidad?liderId=" + julio);
        assertThat(detalle).contains(medicion.<String>leer("$.calidad.explicacion"),
                "Aprovechamiento real, por ahora", "1 de 9 entregados ya se sabe", "11,1 %", "están bien: no bajan la calidad");
        assertThat(textoDelReporte("?liderId=" + julio)).contains(medicion.<String>leer("$.calidad.explicacion"));
        assertThat(textoDelReporte("").replace(" ", "")).contains("50%");

        campana = crearCampana("Campaña B");
        assertThat(get("/lideres/" + julio + "/reporte").codigo()).isEqualTo(404);
    }

    @Test
    void elDetalladoBajaHastaLasRamasEscogidasYLosTotalesNoCambian() {
        String sara = crear("/lideres", Map.of("nombre", "Sara Peña", "liderPadreId", julio));
        String luis = crear("/lideres", Map.of("nombre", "Luis Prueba", "liderPadreId", sara));
        String grupo = crear("/grupos", Map.of("nombre", "Nueva Generación"));
        put("/lideres/" + julio + "/grupo", Map.of("grupoId", grupo));
        hoja(marta, "2026-12-20", "marta.pdf", 1, 8000, 2);
        hoja(julio, "2026-12-21", "julio.pdf", 1, 8001, 3);
        hoja(sara, "2026-12-21", "sara.pdf", 1, 8010, 2);
        hoja(luis, "2026-12-21", "luis.pdf", 1, 8011, 3);

        String todo = textoDelReporte("/reporte/detallado", "?con=" + campana + "&todosUnoPorUno=true");
        assertThat(todo).contains("uso interno", "10 de 10 registros, de 4 personas", "Nueva Generación › Julio Prueba › Sara Peña",
                "Entregó directamente: 2.", "Con toda su gente: 5. Sirven 0 y faltan 4 por comprobar", "Le cuenta a Marta Prueba, que la entregó antes.",
                "También la entregó después Julio Prueba.");
        // Lo que entregó directamente cada persona suma el total de arriba.
        assertThat(java.util.regex.Pattern.compile("Entregó directamente: (\\d+)").matcher(todo).results()
                .mapToInt(r -> Integer.parseInt(r.group(1))).sum()).isEqualTo(10);

        // Si no se pide todo, los que cuentan van por puesto y solo se listan los que no.
        String corto = textoDelReporte("/reporte/detallado", "?con=" + campana);
        assertThat(corto).contains("los que no cuentan van uno por uno (2 de 10 registros, de 4 personas)", "1900008001", "1900008011")
                .doesNotContain("1900008000", "1900008003", "1900008010", "1900008013");
        assertThat(corto.replace(" ", "")).contains("Cuentan,porpuestodevotación(2)");

        String sinSara = textoDelReporte("/reporte/detallado", "?con=" + grupo + "&sin=" + sara + "&con=" + luis + "&todosUnoPorUno=true");
        assertThat(sinSara).contains("De 10 entregados, falta comprobar 8", "6 de 10 registros, de 2 personas", "1900008003", "1900008013")
                .doesNotContain("1900008010", "1900008000");
        assertThat(sinSara.replace(" ", "")).contains("SaraPeñaenresumen2020", "MartaPruebaenresumen2020");

        String repetidos = textoDelReporte("/lideres/" + julio + "/reporte/detallado", "?con=" + julio + "&situacion=REPETIDO_DESPUES");
        assertThat(repetidos).contains("solo van los de \"Repetidos, llegaron después\"", "Julio Prueba y su gente",
                "2 de 8 registros, de 2 personas", "De 8 entregados, falta comprobar 6").doesNotContain("1900008013", "por puesto");
        assertThat(textoDelReporte("/grupos/" + grupo + "/reporte/detallado", "?con=" + grupo + "&situacion=REPETIDO_PRIMERO"))
                .contains("1 de 8 registros, de 1 persona", "Grupo Nueva Generación");
        assertThat(textoDelReporte("/reporte/detallado", "")).contains("Todo va en resumen").doesNotContain("19000080");

        campana = crearCampana("Campaña B");
        assertThat(get("/lideres/" + julio + "/reporte/detallado?con=" + julio).codigo()).isEqualTo(404);
        assertThat(get("/grupos/" + grupo + "/reporte/detallado?con=" + grupo).codigo()).isEqualTo(404);
    }

    @Test
    void elReporteDeUnaCampanaVaciaLoDiceYNoSacaElDeUnLiderDeOtra() {
        assertThat(textoDelReporte("")).contains("Todavía no hay registros entregados.");
        campana = crearCampana("Campaña B");
        assertThat(textoDelReporte("")).contains("Campaña B").doesNotContain("Marta");
        assertThat(get("/reporte?liderId=" + marta).codigo()).isEqualTo(404);
    }

    @Test
    void unaHojaRepetidaConGenteAgregadaRestaSoloALosQueYaEstaban() {
        hoja(julio, "2026-12-21", "lunes.pdf", 1, 1000, 10);
        hoja(julio, "2026-12-22", "otra-foto.jpg", 1, 1000, 12);

        Respuesta e = get("/explicacion?liderId=" + julio);

        assertThat(e.<String>leer("$.restas[0].motivo")).isEqualTo("HOJA_REPETIDA");
        assertThat(e.<Integer>leer("$.restas[0].cantidad")).isEqualTo(10);
        assertThat(e.<Integer>leer("$.cuentan")).isEqualTo(12);
    }

    @Test
    void elPrimeroEsQuienEntregoAntesAunqueSeRegistreDespues() {
        hoja(julio, "2026-12-22", "julio.pdf", 1, 1000, 1);
        hoja(marta, "2026-12-21", "marta.pdf", 1, 1000, 1);

        assertThat(get("/apoyos?liderId=" + marta).<String>leer("$[0].situacion")).isEqualTo("REPETIDO_PRIMERO");
        assertThat(get("/apoyos?liderId=" + julio).<String>leer("$[0].situacion")).isEqualTo("REPETIDO_DESPUES");
        assertThat(entregadosPor("situacion=REPETIDO_DESPUES")).isEqualTo("[\"Julio Prueba\"]");
        assertThat(conteos(get("/resumen"), marta)).startsWith("1 cuentan");
    }

    @Test
    void unaFotoDuplicadaSePuedeConfirmarYQuedaMarcada() {
        apoyo(marta, CEDULA, "DIGITACION");
        String foto = apoyo(marta, CEDULA, "FOTO").leer("$.id");

        Respuesta confirmada = post("/apoyos/" + foto + "/confirmacion", Map.of("cedula", CEDULA, "nombre", "Ana Prueba"));

        assertThat(confirmada.codigo()).isEqualTo(200);
        assertThat(confirmada.<String>leer("$.situacion")).isEqualTo("DUPLICADO_PROPIO");
    }

    @Test
    void elRegistroDelPrimeroPasaDeGrisAAmarilloYElDelSegundoEntraEnRojo() {
        assertThat(apoyo(marta, CEDULA, "DIGITACION").<String>leer("$.situacion")).isEqualTo("SIN_VALIDAR");

        Respuesta segundo = apoyo(julio, CEDULA, "DIGITACION");

        assertThat(segundo.<String>leer("$.situacion")).isEqualTo("REPETIDO_DESPUES");
        assertThat(segundo.<String>leer("$.advertencia")).contains("Marta Prueba", "No cuenta aquí");
        Respuesta listado = get("/apoyos?liderId=" + marta);
        assertThat(listado.<String>leer("$[0].situacion")).isEqualTo("REPETIDO_PRIMERO");
        assertThat(listado.<String>leer("$[0].advertencia")).contains("Julio Prueba");
        assertThat(conteos(get("/resumen"), marta)).isEqualTo("1 cuentan: 0 sin validar, 1 primero, 0 después, 0 por revisar");
        assertThat(conteos(get("/resumen"), julio)).isEqualTo("0 cuentan: 0 sin validar, 0 primero, 1 después, 0 por revisar");
    }

    @Test
    void siTresLideresLaTraenSoloElPrimeroQuedaEnAmarillo() {
        String lina = crearLider(campana, "Lina Prueba");
        apoyo(marta, CEDULA, "DIGITACION");
        apoyo(julio, CEDULA, "DIGITACION");
        apoyo(lina, CEDULA, "DIGITACION");

        assertThat(get("/apoyos").<Object>leer("$[*].situacion").toString())
                .isEqualTo("[\"REPETIDO_PRIMERO\",\"REPETIDO_DESPUES\",\"REPETIDO_DESPUES\"]");
        assertThat(get("/apoyos").<Object>leer("$[1].otrosLideres").toString())
                .isEqualTo("[\"Marta Prueba\",\"Lina Prueba\"]");
    }

    @Test
    void unaFotoSinRevisarNoLePoneAdvertenciaANadie() {
        apoyo(julio, CEDULA, "FOTO");

        assertThat(apoyo(marta, CEDULA, "DIGITACION").<String>leer("$.situacion")).isEqualTo("SIN_VALIDAR");
        assertThat(get("/apoyos?liderId=" + julio).<String>leer("$[0].situacion")).isEqualTo("POR_REVISAR");
    }

    @Test
    void elResumenDaPorcentajesYSumaLosSublideresAlLider() {
        String sara = crear("/lideres", Map.of("nombre", "Sara Prueba", "liderPadreId", marta));
        apoyo(marta, CEDULA, "DIGITACION");
        apoyo(sara, CEDULA, "DIGITACION");
        apoyo(sara, "1900000102", "DIGITACION");
        apoyo(sara, "1900000103", "FOTO");

        Map<String, Object> fila = fila(get("/resumen"), marta);
        assertThat(JsonPath.<Integer>read(fila, "$.propio.entregados")).isEqualTo(1);
        assertThat(JsonPath.<Integer>read(fila, "$.conSublideres.entregados")).isEqualTo(4);
        assertThat(JsonPath.<Integer>read(fila, "$.conSublideres.cuentan.cantidad")).isEqualTo(2);
        assertThat(JsonPath.<Double>read(fila, "$.conSublideres.cuentan.porcentaje")).isEqualTo(50.0);
        assertThat(JsonPath.<Double>read(fila, "$.conSublideres.repetidosDespues.porcentaje")).isEqualTo(25.0);
        assertThat(JsonPath.<String>read(fila, "$.conSublideres.descripcion")).startsWith("Entregó 4 y cuentan 2 (50,0 %).");
        assertThat(JsonPath.<String>read(fila(get("/resumen"), julio), "$.propio.descripcion"))
                .isEqualTo("Todavía no ha entregado registros.");
    }

    @Test
    void elListadoDeCualquieraSeVeSoloOConTodoSuGrupo() {
        String sara = crear("/lideres", Map.of("nombre", "Sara Prueba", "liderPadreId", marta));
        String luis = crear("/lideres", Map.of("nombre", "Luis Prueba", "liderPadreId", sara));
        apoyo(marta, "1900000301", "DIGITACION");
        apoyo(sara, "1900000302", "DIGITACION");
        apoyo(luis, "1900000303", "FOTO");
        apoyo(julio, "1900000304", "DIGITACION");

        assertThat(entregadosPor("liderId=" + sara)).isEqualTo("[\"Sara Prueba\"]");
        assertThat(entregadosPor("liderId=" + sara + "&conSublideres=true")).isEqualTo("[\"Sara Prueba\",\"Luis Prueba\"]");
        assertThat(entregadosPor("liderId=" + marta + "&conSublideres=true"))
                .isEqualTo("[\"Marta Prueba\",\"Sara Prueba\",\"Luis Prueba\"]");
        assertThat(entregadosPor("liderId=" + marta + "&conSublideres=true&estado=POR_REVISAR"))
                .isEqualTo("[\"Luis Prueba\"]");
        assertThat(get("/apoyos?liderId=" + UUID.randomUUID()).codigo()).isEqualTo(404);
    }

    @Test
    void unGrupoEncabezaAVariosLideresYSusSublideresEntranConEllos() {
        String sara = crear("/lideres", Map.of("nombre", "Sara Prueba", "liderPadreId", marta));
        String lina = crearLider(campana, "Lina Prueba");
        String grupo = crear("/grupos", Map.of("nombre", "Nueva Generación"));
        apoyo(marta, CEDULA, "DIGITACION");
        apoyo(sara, "1900000102", "DIGITACION");
        apoyo(julio, CEDULA, "DIGITACION");
        apoyo(lina, "1900000103", "DIGITACION");

        assertThat(put("/lideres/" + marta + "/grupo", Map.of("grupoId", grupo)).codigo()).isEqualTo(200);
        assertThat(put("/lideres/" + julio + "/grupo", Map.of("grupoId", grupo)).codigo()).isEqualTo(200);

        Respuesta resumen = get("/grupos/resumen");
        assertThat(resumen.<String>leer("$[0].nombre")).isEqualTo("Nueva Generación");
        assertThat(resumen.<Integer>leer("$[0].lideres")).isEqualTo(2);
        assertThat(resumen.<Integer>leer("$[0].sublideres")).isEqualTo(1);
        assertThat(resumen.<Integer>leer("$[0].totales.entregados")).isEqualTo(3);
        // Marta y Julio trajeron a la misma persona: en el grupo cuenta una vez.
        assertThat(resumen.<Integer>leer("$[0].totales.cuentan.cantidad")).isEqualTo(2);
        assertThat(entregadosPor("grupoId=" + grupo))
                .isEqualTo("[\"Marta Prueba\",\"Sara Prueba\",\"Julio Prueba\"]");

        assertThat(pedir(HttpMethod.DELETE, "/api/campanas/" + campana + "/lideres/" + marta + "/grupo", null).codigo())
                .isEqualTo(200);
        assertThat(entregadosPor("grupoId=" + grupo)).isEqualTo("[\"Julio Prueba\"]");
    }

    @Test
    void losGruposTienenNombreUnicoSoloAgrupanLideresYNoCruzanCampanas() {
        String sara = crear("/lideres", Map.of("nombre", "Sara Prueba", "liderPadreId", marta));
        String grupo = crear("/grupos", Map.of("nombre", "Nueva Generación"));

        assertThat(post("/grupos", Map.of("nombre", "nueva  generación")).codigo()).isEqualTo(409);
        assertThat(put("/lideres/" + sara + "/grupo", Map.of("grupoId", grupo)).codigo()).isEqualTo(409);

        campana = crearCampana("Campaña B");
        String liderDeB = crearLider(campana, "Lina Prueba");
        assertThat(get("/grupos").cuerpo()).isEqualTo("[]");
        assertThat(get("/apoyos?grupoId=" + grupo).codigo()).isEqualTo(404);
        assertThat(put("/lideres/" + liderDeB + "/grupo", Map.of("grupoId", grupo)).codigo()).isEqualTo(404);
        assertThat(post("/grupos", Map.of("nombre", "Nueva Generación")).codigo()).isEqualTo(201);
    }

    @Test
    void cadaQuienSumaLoDeTodosLosQueTienePorDebajo() {
        // Marta -> Sara -> Luis -> Rosa, y Pablo también debajo de Sara. Julio va aparte.
        String sara = crear("/lideres", Map.of("nombre", "Sara Prueba", "liderPadreId", marta));
        String luis = crear("/lideres", Map.of("nombre", "Luis Prueba", "liderPadreId", sara));
        String rosa = crear("/lideres", Map.of("nombre", "Rosa Prueba", "liderPadreId", luis));
        String pablo = crear("/lideres", Map.of("nombre", "Pablo Prueba", "liderPadreId", sara));
        int numero = 1900000200;
        for (String lider : java.util.List.of(marta, sara, luis, rosa, pablo, julio)) {
            apoyo(lider, String.valueOf(numero++), "DIGITACION");
        }

        Respuesta resumen = get("/resumen");
        assertThat(entregadosConSublideres(resumen, marta)).isEqualTo(5);
        assertThat(entregadosConSublideres(resumen, sara)).isEqualTo(4);
        assertThat(entregadosConSublideres(resumen, luis)).isEqualTo(2);
        assertThat(entregadosConSublideres(resumen, rosa)).isEqualTo(1);
        assertThat(entregadosConSublideres(resumen, pablo)).isEqualTo(1);
        assertThat(entregadosConSublideres(resumen, julio)).isEqualTo(1);
        assertThat(JsonPath.<Integer>read(fila(resumen, marta), "$.propio.entregados")).isEqualTo(1);
    }

    @Test
    void loQueVieneDeFotoCuentaSoloCuandoUnaPersonaLoConfirma() {
        String id = apoyo(marta, "7900000101", "FOTO").leer("$.id");
        assertThat(conteos(get("/resumen"), marta)).isEqualTo("0 cuentan: 0 sin validar, 0 primero, 0 después, 1 por revisar");

        Respuesta confirmado = post("/apoyos/" + id + "/confirmacion", Map.of("cedula", CEDULA, "nombre", "Ana Prueba"));

        assertThat(confirmado.codigo()).isEqualTo(200);
        assertThat(confirmado.<String>leer("$.cedulaLeida")).isEqualTo("7900000101");
        assertThat(conteos(get("/resumen"), marta)).isEqualTo("1 cuentan: 1 sin validar, 0 primero, 0 después, 0 por revisar");
        // Ya se revisó: no se descarta después.
        assertThat(post("/apoyos/" + id + "/descarte", Map.of("motivo", "Tachado")).codigo()).isEqualTo(409);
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
        assertThat(get("/apoyos?conSublideres=true&liderId=" + liderDeA).codigo()).isEqualTo(404);
        assertThat(get("/resumen").cuerpo()).isEqualTo("[]");
        assertThat(apoyo(liderDeA, CEDULA, "DIGITACION").codigo()).isEqualTo(404);
        assertThat(post("/lideres", Map.of("nombre", "Sub", "liderPadreId", liderDeA)).codigo()).isEqualTo(404);
        assertThat(post("/apoyos/" + idApoyo + "/confirmacion", Map.of("cedula", CEDULA, "nombre", "Ana")).codigo())
                .isEqualTo(404);
        assertThat(post("/apoyos/" + idApoyo + "/descarte", Map.of("motivo", "Tachado")).codigo()).isEqualTo(404);
    }

    @Test
    void laMismaPersonaPuedeApoyarADosCampanasSinSerRepetida() {
        apoyo(marta, CEDULA, "DIGITACION");

        campana = crearCampana("Campaña B");
        String liderDeB = crearLider(campana, "Lina Prueba");
        apoyo(liderDeB, CEDULA, "DIGITACION");

        assertThat(conteos(get("/resumen"), liderDeB)).isEqualTo("1 cuentan: 1 sin validar, 0 primero, 0 después, 0 por revisar");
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

    @Test
    void laFichaArmaLaCampanaConSuNombreSuPartidoYSuColor() {
        Respuesta creada = pedir(HttpMethod.POST, "/api/campanas", Map.of("ficha", ficha(
                "  Eva   Gil ", Map.of("tipo", "PARTIDO", "partido", "ALIANZA_VERDE"))));
        assertThat(creada.codigo()).isEqualTo(201);
        assertThat(creada.<String>leer("$.nombre")).isEqualTo("Edil - Eva Gil");
        assertThat(creada.<String>leer("$.aval.partido.color")).isEqualTo("#017C3D");
        assertThat(creada.<Object>leer("$.color")).isNull();

        // Lo que se guarda es lo mismo que se respondió al crearla.
        campana = creada.leer("$.id");
        Map<String, Object> respondida = creada.leer("$");
        respondida.remove("creadaEn");
        assertThat(deLaLista(campana)).containsAllEntriesOf(respondida);

        // Un líder y sus registros siguen ahí aunque cambien el candidato, el cargo y quien lo respalda.
        crearLider(campana, "Marta Prueba");
        Map<String, Object> otra = new java.util.HashMap<>(ficha("Eva Gil", Map.of(
                "tipo", "COALICION", "agrupacion", "Juntos por la Localidad")));
        otra.put("territorio", Map.of("cargo", "GOBERNACION", "departamento", "Bolívar"));
        otra.put("color", "#7a2a90");
        assertThat(put("/ficha", otra).codigo()).isEqualTo(200);
        Map<String, Object> guardada = deLaLista(campana);
        assertThat(guardada).containsEntry("nombre", "Gobernación - Eva Gil").containsEntry("color", "#7A2A90");
        assertThat(guardada.get("aval").toString()).contains("Juntos por la Localidad");
        assertThat(get("/lideres").cuerpo()).contains("Marta Prueba");

        // El territorio también se puede cambiar solo, y no se lleva por delante lo demás.
        put("/territorio", Map.of("cargo", "ALCALDIA", "departamento", "Bolívar", "municipio", "Cartagena"));
        assertThat(deLaLista(campana)).containsEntry("nombre", "Alcaldía - Eva Gil").containsEntry("color", "#7A2A90");

        assertThat(estado("CERRADA")).isEqualTo(200);
        assertThat(put("/ficha", otra).codigo()).isEqualTo(409);
    }

    @Test
    void laFichaPuedeNoTenerAvalPeroNoTenerloAMedias() {
        Respuesta sinAval = pedir(HttpMethod.POST, "/api/campanas", Map.of("ficha", ficha("Eva Gil", null)));
        assertThat(sinAval.codigo()).isEqualTo(201);
        assertThat(sinAval.<Object>leer("$.aval")).isNull();

        assertThat(crearConFicha(ficha(" ", null))).isEqualTo(400);
        assertThat(crearConFicha(ficha("Eva Gil", Map.of("tipo", "PARTIDO", "partido", "NO_EXISTE")))).isEqualTo(400);
        assertThat(crearConFicha(ficha("Eva Gil", Map.of("tipo", "PARTIDO")))).isEqualTo(400);
        assertThat(crearConFicha(ficha("Eva Gil", Map.of("tipo", "FIRMAS")))).isEqualTo(400);
        assertThat(crearConFicha(Map.of("candidato", "Eva Gil"))).isEqualTo(400);
        Map<String, Object> colorRaro = new java.util.HashMap<>(ficha("Eva Gil", null));
        colorRaro.put("color", "rojo");
        assertThat(crearConFicha(colorRaro)).isEqualTo(400);
    }

    @Test
    void unPartidoQuePierdeLaPersoneriaYaNoSeOfrecePeroSusCampanasLoConservan() {
        jdbc.sql("insert into partido (codigo, nombre, color) values ('PRUEBA', 'Partido de Prueba', '#123456')").update();
        campana = pedir(HttpMethod.POST, "/api/campanas", Map.of("ficha", ficha(
                "Eva Gil", Map.of("tipo", "PARTIDO", "partido", "PRUEBA")))).leer("$.id");
        assertThat(pedir(HttpMethod.GET, "/api/partidos", null).cuerpo()).contains("Partido de Prueba", "Partido Alianza Verde");

        jdbc.sql("update partido set vigente = false where codigo = 'PRUEBA'").update();

        assertThat(pedir(HttpMethod.GET, "/api/partidos", null).cuerpo()).doesNotContain("Partido de Prueba");
        assertThat(deLaLista(campana).get("aval").toString()).contains("Partido de Prueba");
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

    private static Map<String, Object> ficha(String candidato, Map<String, String> aval) {
        Map<String, Object> ficha = new java.util.HashMap<>();
        ficha.put("candidato", candidato);
        ficha.put("territorio", Map.of("cargo", "EDIL", "departamento", "Bolívar", "municipio", "Cartagena",
                "localidad", "De la Virgen y Turística"));
        ficha.put("aval", aval);
        return ficha;
    }

    private int crearConFicha(Map<String, ?> ficha) {
        return pedir(HttpMethod.POST, "/api/campanas", Map.of("ficha", ficha)).codigo();
    }

    private Map<String, Object> deLaLista(String campanaId) {
        return pedir(HttpMethod.GET, "/api/campanas", null)
                .<java.util.List<Map<String, Object>>>leer("$[?(@.id == '" + campanaId + "')]").getFirst();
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

    @Test
    void elVerdeEsParaQuienNoSeRepiteYEstaEnElCenso() {
        territorio("ALCALDIA", "Cartagena de Indias", null);
        apoyo(marta, CEDULA, "DIGITACION");
        apoyo(marta, "1900000102", "DIGITACION");
        apoyo(julio, "1900000102", "DIGITACION");
        assertThat(get("/validacion/pendientes").<Object>leer("$[*].cedula").toString())
                .isEqualTo("[\"1900000101\",\"1900000102\"]");

        Respuesta sola = enCenso(CEDULA);
        enCenso("1900000102");

        assertThat(sola.<String>leer("$[0].situacion")).isEqualTo("VALIDADO");
        assertThat(sola.<String>leer("$[0].advertencia"))
                .startsWith("No se repite. En el censo: vota en COLEGIO DE PRUEBA, CARTAGENA (BOLIVAR), mesa 4. Consultada el ");
        assertThat(sola.<Boolean>leer("$[0].censo.provisional")).isTrue();
        assertThat(sola.<String>leer("$[0].censo.puestoDeLaHoja")).isEqualTo("SIN_DATO");
        assertThat(get("/validacion/pendientes").<java.util.List<?>>leer("$")).isEmpty();
        // Con el censo definitivo, lo consultado antes se vuelve a preguntar.
        assertThat(consultas.pendientes(UUID.fromString(campana), 50, java.time.Instant.now().plusSeconds(60))).hasSize(2);
        // Una repetida sigue amarilla y roja aunque esté en el censo.
        assertThat(get("/apoyos").<Object>leer("$[*].situacion").toString())
                .isEqualTo("[\"VALIDADO\",\"REPETIDO_PRIMERO\",\"REPETIDO_DESPUES\"]");
        assertThat(get("/apoyos?situacion=VALIDADO").<java.util.List<?>>leer("$")).hasSize(1);
        Map<String, Object> fila = fila(get("/resumen"), marta);
        assertThat(JsonPath.<Integer>read(fila, "$.propio.validados.cantidad")).isEqualTo(1);
        assertThat(JsonPath.<Integer>read(fila, "$.propio.cuentan.cantidad")).isEqualTo(2);
    }

    @Test
    void loQueLaRegistraduriaNoEncuentraDejaDeContarYSeExplica() {
        territorio("ALCALDIA", "Cartagena de Indias", null);
        apoyo(marta, CEDULA, "DIGITACION");

        Respuesta fuera = post("/validacion", Map.of("cedula", CEDULA, "resultado", "FUERA_DEL_CENSO",
                "novedad", "No se encuentra en el censo"));

        assertThat(fuera.<String>leer("$[0].situacion")).isEqualTo("FUERA_DEL_CENSO");
        assertThat(fuera.<String>leer("$[0].advertencia")).contains("(\"No se encuentra en el censo\")");
        assertThat(get("/explicacion").<String>leer("$.resumen")).isEqualTo(
                "Se entregaron 1 y cuentan 0. No cuentan 1: 1 que la Registraduría no encontró en el censo.");

        // Consultar otra vez reemplaza la respuesta.
        assertThat(enCenso(CEDULA).<String>leer("$[0].situacion")).isEqualTo("VALIDADO");
    }

    @Test
    void siElPuestoDeLaHojaEsOtroLoAdvierte() {
        territorio("ALCALDIA", "Cartagena de Indias", null);
        post("/apoyos", Map.of("liderId", marta, "cedula", CEDULA, "nombre", "Ana Prueba",
                "puestoReportado", "Escuela Otro Barrio", "origen", "DIGITACION"));

        Respuesta r = enCenso(CEDULA);

        assertThat(r.<String>leer("$[0].censo.puestoDeLaHoja")).isEqualTo("DISTINTO");
        assertThat(r.<String>leer("$[0].advertencia")).contains("Ojo: la hoja dice \"Escuela Otro Barrio\"");
    }

    @Test
    void soloSeAnotanConsultasDePersonasDeLaCampana() {
        territorio("ALCALDIA", "Cartagena de Indias", null);
        apoyo(marta, CEDULA, "DIGITACION");
        String otra = crearCampana("Campaña B");

        assertThat(enCenso("1900000999").codigo()).isEqualTo(404);
        // La otra campaña no ha dicho a qué cargo aspira: todavía no puede validar.
        assertThat(pedir(HttpMethod.GET, "/api/campanas/" + otra + "/validacion/pendientes", null).codigo())
                .isEqualTo(409);
        assertThat(post("/validacion", Map.of("cedula", CEDULA, "resultado", "EN_CENSO"))
                .codigo()).isEqualTo(400);
    }

    @Test
    void quienVotaFueraDelTerritorioSeDescuentaSegunElCargo() {
        apoyo(marta, CEDULA, "DIGITACION");
        apoyo(marta, "1900000102", "FOTO");
        apoyo(marta, "1900000103", "DIGITACION");
        String foto = get("/apoyos").leer("$[1].id");
        post("/apoyos/" + foto + "/confirmacion", Map.of("cedula", "1900000102", "nombre", "Ana Prueba"));
        territorio("ALCALDIA", "Cartagena", null);

        enCenso(CEDULA);
        Respuesta bogota = votaEn("1900000102", "BOGOTA D.C.", "BOGOTA. D.C.");
        votaEn("1900000103", "BOLIVAR", "TURBACO");

        assertThat(bogota.<String>leer("$[0].situacion")).isEqualTo("FUERA_DEL_TERRITORIO");
        assertThat(bogota.<String>leer("$[0].advertencia"))
                .startsWith("No cuenta: la campaña es a la alcaldía de Cartagena y esta persona vota en otra parte. ")
                .endsWith("Como se leyó de una foto, compara antes el número con el de la hoja.");
        Respuesta explicacion = get("/explicacion");
        assertThat(explicacion.<String>leer("$.resumen")).isEqualTo(
                "Se entregaron 3 y cuentan 1. No cuentan 2: 2 que votan fuera del territorio de la campaña.");
        assertThat(explicacion.<Object>leer("$.restas[0].detalle").toString())
                .isEqualTo("[\"BOGOTA. D.C. (BOGOTA D.C.): 1\",\"TURBACO (BOLIVAR): 1\"]");

        // Para la gobernación, el de Turbaco sí sirve.
        territorio("GOBERNACION", null, null);
        assertThat(get("/apoyos").<Object>leer("$[*].situacion").toString())
                .isEqualTo("[\"VALIDADO\",\"FUERA_DEL_TERRITORIO\",\"VALIDADO\"]");
    }

    @Test
    void paraEdilHayQueSaberEnQueLocalidadQuedaElPuesto() {
        apoyo(marta, CEDULA, "DIGITACION");
        territorio("EDIL", "Cartagena", "De la Virgen y Turística");

        Respuesta sinSaber = enCenso(CEDULA);
        assertThat(sinSaber.<String>leer("$[0].situacion")).isEqualTo("SIN_VALIDAR");
        assertThat(sinSaber.<String>leer("$[0].advertencia")).endsWith(" Falta decir en qué localidad queda ese puesto.");

        ubicar("Localidad 2 DE LA VIRGEN Y TURISTICA");
        assertThat(get("/apoyos").<String>leer("$[0].situacion")).isEqualTo("VALIDADO");
        ubicar("Industrial y de la Bahía");
        assertThat(get("/apoyos").<String>leer("$[0].situacion")).isEqualTo("FUERA_DEL_TERRITORIO");
    }

    @Test
    void unMunicipioQueLaRegistraduriaEscribeDistintoEsElMismo() {
        apoyo(marta, CEDULA, "DIGITACION");
        territorio("ALCALDIA", "Santa Cruz de Mompox", null);
        for (String[] lugar : new String[][] {{"Mompós", "MOMPOS"}, {"Río Viejo", "RIOVIEJO"},
                {"Arroyohondo", "ARROYO HONDO"}, {"Tiquisio", "TIQUISIO (PTO. RICO)"}}) {
            territorio("ALCALDIA", lugar[0], null);
            assertThat(votaEn(CEDULA, "BOLIVAR", lugar[1]).<String>leer("$[0].situacion")).as(lugar[0]).isEqualTo("VALIDADO");
        }
        assertThat(votaEn(CEDULA, "BOLIVAR", "MOMPOS").<String>leer("$[0].situacion")).isEqualTo("FUERA_DEL_TERRITORIO");
    }

    @Test
    void laListaDePuestosSugiereLaLocalidadPeroNoLaDecide() {
        apoyo(marta, CEDULA, "DIGITACION");
        territorio("EDIL", "Cartagena", "De la Virgen y Turística");
        Map<String, Object> respuesta = new java.util.HashMap<>(Map.of("cedula", CEDULA, "resultado", "EN_CENSO",
                "departamento", "BOLIVAR", "municipio", "CARTAGENA", "puesto", "Arroyo de Piedra"));

        Respuesta sugerida = post("/validacion", respuesta);
        assertThat(sugerida.<String>leer("$[0].censo.localidadSugerida")).isEqualTo("LOC. 2 LA VIRGEN Y TURISTICA");
        assertThat(sugerida.<String>leer("$[0].situacion")).isEqualTo("SIN_VALIDAR");

        assertThat(put("/validacion/puestos", Map.of("municipio", "CARTAGENA", "puesto", "Arroyo de Piedra",
                "localidad", "LOC. 2 LA VIRGEN Y TURISTICA")).codigo()).isEqualTo(204);
        assertThat(get("/apoyos").<String>leer("$[0].situacion")).isEqualTo("VALIDADO");

        // La fuente trae el nombre cortado.
        respuesta.put("puesto", "IE FRANCISCO DE PAULA SANTANDER");
        assertThat(post("/validacion", respuesta).<String>leer("$[0].censo.localidadSugerida")).startsWith("LOC");
    }

    @Test
    void estanLosPuestosDeTodosLosMunicipiosDeBolivar() {
        Respuesta todos = pedir(HttpMethod.GET, "/api/puestos", null);
        assertThat(todos.<String>leer("$.eleccion")).isEqualTo("Nacionales 2026");
        assertThat(todos.<java.util.List<String>>leer("$.puestos[*].codigoDane")).hasSize(639)
                .satisfies(codigos -> assertThat(new java.util.HashSet<>(codigos)).hasSize(46));
        assertThat(jdbc.sql("""
                select distinct municipio from puesto_votacion
                where clave_lugar(municipio) <> clave_lugar(municipio_registraduria)""").query(String.class).list()).isEmpty();
        assertThat(new java.util.HashSet<>(pedir(HttpMethod.GET, "/api/puestos?municipio=Mompós", null)
                .<java.util.List<String>>leer("$.puestos[*].municipioRegistraduria"))).containsExactly("MOMPOS");
        assertThat(pedir(HttpMethod.GET, "/api/puestos?municipio=cartagena&nombre=arroyo de piedra", null)
                .<java.util.List<String>>leer("$.puestos[*].nombre")).containsExactly("ARROYO DE PIEDRA", "ARROYO DE PIEDRA 2 ARROYO DE LAS CANOAS");
        assertThat(jdbc.sql("select count(*) from puesto_votacion where eleccion = 'Territoriales 2023'")
                .query(Integer.class).single()).isEqualTo(622);
    }

    @Test
    void corregirUnaMalLeidaBorraLoConsultadoDeLaOtraPersona() {
        territorio("ALCALDIA", "Cartagena", null);
        String id = apoyo(marta, CEDULA, "DIGITACION").leer("$.id");
        votaEn(CEDULA, "ANTIOQUIA", "MEDELLIN");

        Respuesta corregido = post("/apoyos/" + id + "/correccion",
                Map.of("cedula", "1900000107", "nombre", "Ana Prueba"));

        assertThat(corregido.<String>leer("$.situacion")).isEqualTo("SIN_VALIDAR");
        assertThat(jdbc.sql("select count(*) from consulta_censo where campana_id = cast(? as uuid)")
                .param(campana).query(Integer.class).single()).isZero();
        assertThat(get("/validacion/pendientes").<String>leer("$[0].cedula")).isEqualTo("1900000107");
    }

    @Test
    void unLiderEnDosCampanasParaLaMismaEleccionSaleEnLaAlertaDesdeQueSeRegistra() {
        String nombre = "Líder Único " + UUID.randomUUID();
        String primera = campana;
        String enPrimera = enCampanaDe(nombre, "ALCALDIA", "Cartagena");
        apoyo(enPrimera, "1900000501", "DIGITACION");
        campana = crearCampana("Campaña rival");
        // Mismo territorio escrito de otra forma, el mismo nombre sin tildes, y todavía sin registros.
        String enRival = enCampanaDe(nombre.replace("í", "i").replace("Ú", "U"), "ALCALDIA", "CARTAGENA DE INDIAS");

        assertThat(alerta(enPrimera).get("tipo")).isEqualTo("POSIBLE_MISMO_LIDER");
        assertThat(alerta(enPrimera).get("explicacion").toString()).contains("a la alcaldía de", "Solo coincide el nombre", "Di si es la misma persona");

        cedulaDelLider(primera, enPrimera, "1.900.000.591");
        cedulaDelLider(campana, enRival, "1900000591");
        apoyo(enRival, "1900000501", "DIGITACION");
        assertThat(alerta(enRival).get("tipo")).isEqualTo("MISMO_LIDER");
        assertThat(alerta(enRival).get("explicacion").toString()).endsWith("En las dos entregó a la misma persona.");
        // Lo que cuenta en cada campaña no cambia.
        assertThat(get("/apoyos").<String>leer("$[0].situacion")).isEqualTo("SIN_VALIDAR");

        estado("CERRADA");
        assertThat(alertas(enPrimera, true)).isEmpty();
    }

    @Test
    void dosLideresDistintosQueEntregaronALaMismaGenteTambienSalen() {
        String una = enCampanaDe("Líder Único " + UUID.randomUUID(), "CONCEJO", "Cartagena");
        apoyo(una, "1900000501", "DIGITACION");
        apoyo(una, "1900000502", "DIGITACION");
        apoyo(una, "1900000503", "DIGITACION");
        campana = crearCampana("Campaña rival");
        String otra = enCampanaDe("Líder Único " + UUID.randomUUID(), "CONCEJO", "Cartagena");
        assertThat(alertas(una, true)).isEmpty();
        apoyo(otra, "1900000501", "DIGITACION");
        apoyo(otra, "1900000502", "DIGITACION");

        Map<String, Object> alerta = alerta(una);
        assertThat(alerta.get("tipo")).isEqualTo("PERSONAS_EN_COMUN");
        assertThat(alerta.get("explicacion").toString()).contains("entregaron a 2 personas iguales");
        assertThat(pedir(HttpMethod.GET, ruta(alerta) + "/personas", null).<Object>leer("$[*].cedula").toString())
                .isEqualTo("[\"1900000501\",\"1900000502\"]");

        // Atendida deja de salir; si aparece otra persona repetida, vuelve.
        assertThat(pedir(HttpMethod.POST, ruta(alerta) + "/atencion", Map.of("nota", "Ya hablé con ellos")).codigo())
                .isEqualTo(200);
        assertThat(alertas(una, false)).isEmpty();
        assertThat(alertas(una, true).getFirst().get("nota")).isEqualTo("Ya hablé con ellos");
        apoyo(otra, "1900000503", "DIGITACION");
        assertThat(alertas(una, false)).hasSize(1);
    }

    @Test
    void noHayAlertaSiLasCampanasNoCompitenOLaCedulaDelLiderEsOtra() {
        String nombre = "Líder Único " + UUID.randomUUID();
        String primera = campana;
        String enPrimera = enCampanaDe(nombre, "ALCALDIA", "Cartagena");
        apoyo(enPrimera, "1900000521", "DIGITACION");
        for (String[] otra : new String[][] {{"CONCEJO", "Cartagena"}, {"ALCALDIA", "Turbaco"}}) {
            campana = crearCampana("Otra elección");
            apoyo(enCampanaDe(nombre, otra[0], otra[1]), "1900000521", "DIGITACION");
        }
        campana = crearCampana("Rival con otro líder que se llama igual");
        String homonimo = enCampanaDe(nombre, "ALCALDIA", "Cartagena");
        cedulaDelLider(primera, enPrimera, "1900000592");
        cedulaDelLider(campana, homonimo, "1900000593");

        assertThat(alertas(enPrimera, true)).isEmpty();
    }

    @Test
    void siUnaCampanaNoDiceSuCargoAvisaHastaQueSeAclare() {
        String nombre = "Líder Único " + UUID.randomUUID();
        String primera = enCampanaDe(nombre, "ALCALDIA", "Cartagena");
        campana = crearCampana("Sin cargo");
        String jefe = crearLider(campana, nombre);
        // El líder no entrega nada directamente: todo lo trae su sublíder.
        String sublider = post("/lideres", Map.of("nombre", "Sara Prueba", "liderPadreId", jefe)).leer("$.id");
        apoyo(sublider, "1900000531", "DIGITACION");

        assertThat(alerta(primera).get("explicacion").toString())
                .contains("Con su gente entregó ", "1 registro en \"Sin cargo\"")
                .endsWith("No se sabe si compiten: falta decir a qué cargo aspira \"Sin cargo\".");

        territorio("GOBERNACION", null, null);
        assertThat(alertas(primera, true)).isEmpty();
        territorio("ALCALDIA", "Cartagena", null);
        assertThat(alerta(primera).get("explicacion").toString()).doesNotContain("No se sabe");
    }

    @Test
    void laAlertaSirveEnCualquierNivelDelArbolConGrupoOSinGrupo() {
        String nombre = "Líder Único " + UUID.randomUUID();
        // En una es sublíder de tercer nivel, y la cabeza está en un grupo.
        String cabeza = enCampanaDe("Cabeza Prueba", "ALCALDIA", "Cartagena");
        String segundo = post("/lideres", Map.of("nombre", "Segundo Prueba", "liderPadreId", cabeza)).leer("$.id");
        String tercero = post("/lideres", Map.of("nombre", nombre, "liderPadreId", segundo)).leer("$.id");
        String grupo = post("/grupos", Map.of("nombre", "Nueva Generación")).leer("$.id");
        assertThat(put("/lideres/" + cabeza + "/grupo", Map.of("grupoId", grupo)).codigo()).isLessThan(300);
        apoyo(tercero, "1900000541", "DIGITACION");
        campana = crearCampana("Rival");
        // En la rival es líder, sin grupo, y entrega un sublíder de su sublíder.
        String lider = enCampanaDe(nombre, "ALCALDIA", "Cartagena");
        String hijo = post("/lideres", Map.of("nombre", "Hijo Prueba", "liderPadreId", lider)).leer("$.id");
        String nieto = post("/lideres", Map.of("nombre", "Nieto Prueba", "liderPadreId", hijo)).leer("$.id");
        apoyo(nieto, "1900000542", "DIGITACION");

        assertThat(alerta(tercero).get("tipo")).isEqualTo("POSIBLE_MISMO_LIDER");
        assertThat(alerta(lider).get("explicacion").toString()).contains("1 registro en \"Campaña A\"", "1 registro en \"Rival\"");
    }

    @Test
    void elCodigoReconoceAUnLiderSinCedulaEnTodasLasCampanas() {
        String clave = UUID.randomUUID().toString().replace("-", "");
        String enPrimera = enCampanaDe("Juan " + clave, "ALCALDIA", "Cartagena");
        String codigo = codigoDe(enPrimera);
        campana = crearCampana("Rival");
        String enRival = enCampanaDe("Juan Carlos " + clave + " Gómez", "ALCALDIA", "Cartagena");
        String codigoPropio = codigoDe(enRival);

        assertThat(codigo).matches("L-[0-9]{4,}").isNotEqualTo(codigoPropio);
        assertThat(preguntas(enRival)).hasSize(1);
        assertThat(preguntas(enRival).getFirst().get("motivo")).isEqualTo("NOMBRE_PARECIDO");
        assertThat(alerta(enRival).get("tipo")).isEqualTo("POSIBLE_MISMO_LIDER");

        assertThat(identidad("union", enPrimera, enRival)).isEqualTo(200);
        assertThat(codigoDe(enRival)).isEqualTo(codigo);
        assertThat(preguntas(enRival)).isEmpty();
        assertThat(alerta(enRival).get("tipo")).isEqualTo("MISMO_LIDER");
        assertThat(pedir(HttpMethod.GET, "/api/identidades/" + codigo.toLowerCase(), null).<Object>leer("$[*].campana").toString())
                .isEqualTo("[\"Campaña A\",\"Rival\"]");

        // Era un error: se separan, recupera su código y no se vuelve a preguntar.
        assertThat(pedir(HttpMethod.POST, "/api/identidades/separacion", Map.of("liderId", enRival)).codigo()).isEqualTo(200);
        assertThat(codigoDe(enRival)).isEqualTo(codigoPropio);
        assertThat(preguntas(enRival)).isEmpty();
        assertThat(alertas(enRival, true)).isEmpty();
    }

    @Test
    void alSepararAlDuenoDelCodigoCadaUnoVuelveAlSuyo() {
        String nombre = "Líder Único " + UUID.randomUUID();
        String uno = crearLider(campana, nombre);
        campana = crearCampana("Dos");
        String dos = crearLider(campana, nombre);
        campana = crearCampana("Tres");
        String tres = crearLider(campana, nombre);
        String codigoDeUno = codigoDe(uno);
        String codigoDeDos = codigoDe(dos);
        String codigoDeTres = codigoDe(tres);
        identidad("union", uno, dos);
        identidad("union", dos, tres);

        assertThat(pedir(HttpMethod.POST, "/api/identidades/separacion", Map.of("liderId", uno)).<String>leer("$.codigo"))
                .isEqualTo(codigoDeUno);
        assertThat(codigoDe(dos)).isEqualTo(codigoDe(tres)).isEqualTo(codigoDeDos);
        assertThat(preguntas(uno)).isEmpty();

        pedir(HttpMethod.POST, "/api/identidades/separacion", Map.of("liderId", dos));
        assertThat(codigoDe(dos)).isEqualTo(codigoDeDos);
        assertThat(codigoDe(tres)).isEqualTo(codigoDeTres);
    }

    @Test
    void noSeUnenDosDeLaMismaCampanaNiConCedulasDistintas() {
        String nombre = "Líder Único " + UUID.randomUUID();
        String primera = campana;
        String uno = crearLider(campana, nombre);
        String companero = crear("/lideres", Map.of("nombre", nombre, "esOtraPersona", true));
        assertThat(identidad("union", uno, companero)).isEqualTo(409);
        campana = crearCampana("Otra");
        String otro = crearLider(campana, nombre);
        cedulaDelLider(primera, uno, "1900000594");
        cedulaDelLider(campana, otro, "1900000595");
        assertThat(identidad("union", uno, otro)).isEqualTo(409);

        // Con el compañero sí queda la duda, hasta que alguien diga que no es.
        assertThat(preguntas(otro)).hasSize(1);
        assertThat(identidad("distincion", companero, otro)).isEqualTo(204);
        assertThat(preguntas(otro)).isEmpty();
    }

    @Test
    void elCelularTambienAyudaAReconocerlo() {
        String celular = "3" + String.format("%09d", new java.util.Random().nextInt(1_000_000_000));
        String uno = crearLider(campana, "Marta " + UUID.randomUUID());
        assertThat(put("/lideres/" + uno + "/contacto", Map.of("celular", celular, "apodo", "La Mona")).codigo()).isEqualTo(200);
        campana = crearCampana("Otra");
        String otro = crearLider(campana, "La Mona " + UUID.randomUUID());
        assertThat(put("/lideres/" + otro + "/contacto", Map.of("celular", "+57 " + celular)).codigo()).isEqualTo(200);

        assertThat(preguntas(uno).getFirst().get("motivo")).isEqualTo("CELULAR");
    }

    @Test
    void elDirectorioBuscaPorCedulaLuegoCelularYLuegoNombre() {
        String clave = UUID.randomUUID().toString().replace("-", "");
        String conNombre = crear("/lideres", Map.of("nombre", "Rosa Elena " + clave, "apodo", "La Seño"));
        String conCelular = crear("/lideres", Map.of("nombre", "Otra Prueba", "celular", "3000000951"));
        String conCedula = crear("/lideres", Map.of("nombre", "Tercera Prueba", "cedula", "1900000596"));
        pedir(HttpMethod.POST, "/api/campanas/" + crearCampana("Otra") + "/lideres", Map.of("nombre", "Rosa Elena " + clave));

        Respuesta todos = get("/lideres/directorio?cedula=1900000596&celular=3000000951&nombre=rosa " + clave);
        assertThat(todos.<java.util.List<String>>leer("$[*].lider.id")).containsExactly(conCedula, conCelular, conNombre);
        assertThat(todos.<java.util.List<String>>leer("$[*].motivo")).containsExactly("CEDULA", "CELULAR", "NOMBRE_PARECIDO");
        assertThat(get("/lideres/directorio?nombre=la seño").<java.util.List<String>>leer("$[*].lider.id"))
                .containsExactly(conNombre);
        assertThat(get("/lideres/directorio?nombre=...").<java.util.List<String>>leer("$[*].lider.id")).isEmpty();
        assertThat(get("/lideres/directorio").codigo()).isEqualTo(400);
        // Quien administra sí busca en todas.
        assertThat(pedir(HttpMethod.GET, "/api/identidades/directorio?nombre=" + clave, null)
                .<java.util.List<String>>leer("$[*].campana")).containsExactlyInAnyOrder("Campaña A", "Otra");
    }

    @Test
    void elDirectorioSirveSoloConLaCedulaOSoloConElCelular() {
        String conCedula = crear("/lideres", Map.of("nombre", "Cuarta Prueba", "cedula", "1900000599"));
        String conCelular = crear("/lideres", Map.of("nombre", "Quinta Prueba", "celular", "3000000952"));

        assertThat(get("/lideres/directorio?cedula=1900000599").<java.util.List<String>>leer("$[*].lider.id"))
                .containsExactly(conCedula);
        assertThat(get("/lideres/directorio?celular=3000000952").<java.util.List<String>>leer("$[*].lider.id"))
                .containsExactly(conCelular);
        assertThat(get("/lideres/directorio?cedula=1900000600&celular=3000000953")
                .<java.util.List<String>>leer("$[*].lider.id")).isEmpty();
        assertThat(pedir(HttpMethod.GET, "/api/identidades/directorio?cedula=1900000599", null).codigo()).isEqualTo(200);
        assertThat(post("/lideres", Map.of("cedula", "1900000601")).codigo()).isEqualTo(400);
    }

    @Test
    void noSeInscribeComoNuevoAQuienYaEstaba() {
        crear("/lideres", Map.of("nombre", "Pedro Antonio Ensayo", "cedula", "1900000597"));

        Respuesta parecido = post("/lideres", Map.of("nombre", "pedro ensayo"));
        assertThat(parecido.codigo()).isEqualTo(409);
        assertThat(parecido.<String>leer("$.detail")).contains("Pedro Antonio Ensayo (L-");
        assertThat(post("/lideres", Map.of("nombre", "Pedro Ensayo", "esOtraPersona", true)).codigo()).isEqualTo(201);

        // Con otra cédula es otra persona; con la misma, ni confirmándolo.
        assertThat(post("/lideres", Map.of("nombre", "Pedro Antonio Ensayo", "cedula", "1900000598", "esOtraPersona", true))
                .codigo()).isEqualTo(201);
        assertThat(post("/lideres", Map.of("nombre", "Nadie Parecido", "cedula", "1900000597", "esOtraPersona", true))
                .codigo()).isEqualTo(409);
    }

    @Test
    void reconoceUnNombreEscritoConOtraLetra() {
        crear("/lideres", Map.of("nombre", "Marta Ensayo Gómez"));

        assertThat(post("/lideres", Map.of("nombre", "Martha Gomes")).codigo()).isEqualTo(409);
        assertThat(get("/lideres/directorio?nombre=gomes").<java.util.List<String>>leer("$[*].lider.nombre"))
                .containsExactly("Marta Ensayo Gómez");
        assertThat(post("/lideres", Map.of("nombre", "Sara Gómez")).codigo()).isEqualTo(201);
    }

    private int identidad(String que, String uno, String otro) {
        return pedir(HttpMethod.POST, "/api/identidades/" + que, Map.of("unLiderId", uno, "otroLiderId", otro)).codigo();
    }

    private String codigoDe(String lider) {
        return jdbc.sql("select 'L-' || lpad(codigo::text, 4, '0') from lider where id = cast(? as uuid)")
                .param(lider).query(String.class).single();
    }

    private java.util.List<Map<String, Object>> preguntas(String lider) {
        return pedir(HttpMethod.GET, "/api/identidades/por-aclarar?liderId=" + lider, null).leer("$");
    }

    /** Le pone cargo y territorio a la campaña actual, y le crea un líder. */
    private String enCampanaDe(String lider, String cargo, String municipio) {
        territorio(cargo, municipio, null);
        return crearLider(campana, lider);
    }

    private void cedulaDelLider(String deCampana, String lider, String cedula) {
        assertThat(pedir(HttpMethod.PUT, "/api/campanas/" + deCampana + "/lideres/" + lider + "/cedula",
                Map.of("cedula", cedula)).codigo()).isEqualTo(200);
    }

    private Map<String, Object> alerta(String lider) {
        assertThat(alertas(lider, false)).hasSize(1);
        return alertas(lider, false).getFirst();
    }

    /** Las de este líder: la base la comparten todas las pruebas. */
    private java.util.List<Map<String, Object>> alertas(String lider, boolean tambienAtendidas) {
        return pedir(HttpMethod.GET, "/api/alertas?tambienAtendidas=" + tambienAtendidas, null)
                .leer("$[?(@.una.liderId == '" + lider + "' || @.otra.liderId == '" + lider + "')]");
    }

    private static String ruta(Map<String, Object> alerta) {
        return "/api/alertas/" + JsonPath.read(alerta, "$.una.liderId") + "/" + JsonPath.read(alerta, "$.otra.liderId");
    }

    private void territorio(String cargo, String municipio, String localidad) {
        Map<String, String> datos = new java.util.HashMap<>(Map.of("cargo", cargo, "departamento", "Bolívar"));
        datos.put("municipio", municipio);
        datos.put("localidad", localidad);
        assertThat(put("/territorio", datos).codigo()).isEqualTo(200);
    }

    private void ubicar(String localidad) {
        assertThat(put("/validacion/puestos", Map.of(
                "municipio", "CARTAGENA", "puesto", "COLEGIO DE PRUEBA", "localidad", localidad)).codigo()).isEqualTo(204);
    }

    private Respuesta enCenso(String cedula) {
        return votaEn(cedula, "BOLIVAR", "CARTAGENA");
    }

    private Respuesta votaEn(String cedula, String departamento, String municipio) {
        return post("/validacion", Map.of("cedula", cedula, "resultado", "EN_CENSO", "departamento", departamento,
                "municipio", municipio, "puesto", "COLEGIO DE PRUEBA", "mesa", "4"));
    }

    /** Una hoja inventada con personas de números seguidos, a partir de 1900000000 + desde. */
    private void hoja(String lider, String dia, String archivo, int hoja, int desde, int personas) {
        for (int i = 0; i < personas; i++) {
            Respuesta r = post("/apoyos", Map.of(
                    "liderId", lider, "cedula", String.valueOf(1900000000 + desde + i), "nombre", "Ana Prueba",
                    "origen", "ARCHIVO", "entregadoEl", dia, "archivo", archivo, "hoja", hoja, "renglon", i + 1));
            assertThat(r.codigo()).isEqualTo(201);
        }
    }

    private int estado(String nuevo) {
        return pedir(HttpMethod.PUT, "/api/campanas/" + campana + "/estado", Map.of("estado", nuevo)).codigo();
    }

    private Respuesta post(String ruta, Object datos) {
        return pedir(HttpMethod.POST, "/api/campanas/" + campana + ruta, datos);
    }

    private Respuesta put(String ruta, Object datos) {
        return pedir(HttpMethod.PUT, "/api/campanas/" + campana + ruta, datos);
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

    /** Lo que se lee en el PDF, con cada salto de renglón vuelto un espacio. */
    private String textoDelReporte(String filtro) {
        return textoDelReporte("/reporte", filtro);
    }

    private String textoDelReporte(String ruta, String filtro) {
        var respuesta = http.get().uri("/api/campanas/" + campana + ruta + filtro).exchange().getResponse();
        assertThat(respuesta.getStatus()).isEqualTo(200);
        assertThat(respuesta.getContentType()).isEqualTo("application/pdf");
        assertThat(respuesta.getHeader("Cache-Control")).isEqualTo("no-store");
        try (var pdf = new org.openpdf.text.pdf.PdfReader(respuesta.getContentAsByteArray())) {
            var lector = new org.openpdf.text.pdf.parser.PdfTextExtractor(pdf);
            StringBuilder texto = new StringBuilder();
            for (int hoja = 1; hoja <= pdf.getNumberOfPages(); hoja++) {
                texto.append(lector.getTextFromPage(hoja)).append(' ');
            }
            return texto.toString().replaceAll("\\s+", " ");
        } catch (java.io.IOException e) {
            throw new java.io.UncheckedIOException(e);
        }
    }

    private static Map<String, Object> fila(Respuesta resumen, String lider) {
        return resumen.<java.util.List<Map<String, Object>>>leer("$[?(@.liderId == '" + lider + "')]").getFirst();
    }

    private String entregadosPor(String filtro) {
        return get("/apoyos?" + filtro).<Object>leer("$[*].entregadoPor").toString();
    }

    private static int entregadosConSublideres(Respuesta resumen, String lider) {
        return JsonPath.read(fila(resumen, lider), "$.conSublideres.entregados");
    }

    private static String conteos(Respuesta resumen, String lider) {
        Map<String, Object> fila = fila(resumen, lider);
        return "%s cuentan: %s sin validar, %s primero, %s después, %s por revisar".formatted(
                JsonPath.<Object>read(fila, "$.propio.cuentan.cantidad"),
                JsonPath.<Object>read(fila, "$.propio.sinValidar.cantidad"),
                JsonPath.<Object>read(fila, "$.propio.repetidosPrimero.cantidad"),
                JsonPath.<Object>read(fila, "$.propio.repetidosDespues.cantidad"),
                JsonPath.<Object>read(fila, "$.propio.porRevisar.cantidad"));
    }
}
