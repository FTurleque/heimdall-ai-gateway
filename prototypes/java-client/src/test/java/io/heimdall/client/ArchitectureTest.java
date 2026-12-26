package io.heimdall.client;

import static com.tngtech.archunit.lang.syntax.ArchRuleDefinition.classes;
import static com.tngtech.archunit.lang.syntax.ArchRuleDefinition.noClasses;

import com.tngtech.archunit.core.importer.ImportOption;
import com.tngtech.archunit.junit.AnalyzeClasses;
import com.tngtech.archunit.junit.ArchTest;
import com.tngtech.archunit.lang.ArchRule;

/** ARCH-012: nothing but the JDK and Jackson, no class of the gateway, and nothing written anywhere. */
@AnalyzeClasses(packages = "io.heimdall", importOptions = ImportOption.DoNotIncludeTests.class)
class ArchitectureTest {

    @ArchTest
    static final ArchRule DEPENDS_ON_THE_JDK_AND_JACKSON = classes().that().resideInAPackage("io.heimdall.client..").should()
            .onlyDependOnClassesThat().resideInAnyPackage("io.heimdall.client..", "java..", "com.fasterxml.jackson..");

    @ArchTest
    static final ArchRule WRITES_NO_LOG = noClasses().should().dependOnClassesThat().resideInAnyPackage("java.util.logging..")
            .orShould().dependOnClassesThat().haveFullyQualifiedName("java.lang.System$Logger")
            .orShould().accessField(System.class, "out").orShould().accessField(System.class, "err");
}
