package co.plataformaelectoral;

import static com.tngtech.archunit.lang.syntax.ArchRuleDefinition.classes;
import static com.tngtech.archunit.lang.syntax.ArchRuleDefinition.noClasses;

import com.tngtech.archunit.core.importer.ImportOption;
import com.tngtech.archunit.junit.AnalyzeClasses;
import com.tngtech.archunit.junit.ArchTest;
import com.tngtech.archunit.lang.ArchRule;

/** La arquitectura hexagonal como prueba: si alguien cruza una frontera, el build falla. */
@AnalyzeClasses(packages = "co.plataformaelectoral", importOptions = ImportOption.DoNotIncludeTests.class)
class ArquitecturaTest {

    @ArchTest
    static final ArchRule elDominioSoloConoceJava = classes()
            .that().resideInAPackage("..dominio..")
            .should().onlyDependOnClassesThat().resideInAnyPackage("..dominio..", "java..");

    @ArchTest
    static final ArchRule laAplicacionNoSabeDeHttpNiDeSql = noClasses()
            .that().resideInAPackage("..aplicacion..")
            .should().dependOnClassesThat()
            .resideInAnyPackage("..infraestructura..", "org.springframework.web..", "org.springframework.jdbc..", "java.sql..");

    @ArchTest
    static final ArchRule laWebNoHablaDirectoConLaBase = noClasses()
            .that().resideInAPackage("..infraestructura.web..")
            .should().dependOnClassesThat().resideInAnyPackage("..persistencia..", "..puertos..");
}
