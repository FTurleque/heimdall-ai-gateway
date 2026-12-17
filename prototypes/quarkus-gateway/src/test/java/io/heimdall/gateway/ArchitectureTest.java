package io.heimdall.gateway;

import static com.tngtech.archunit.lang.syntax.ArchRuleDefinition.classes;
import static com.tngtech.archunit.lang.syntax.ArchRuleDefinition.noClasses;

import com.tngtech.archunit.core.importer.ImportOption;
import com.tngtech.archunit.junit.AnalyzeClasses;
import com.tngtech.archunit.junit.ArchTest;
import com.tngtech.archunit.lang.ArchRule;

@AnalyzeClasses(packages = "io.heimdall.gateway", importOptions = ImportOption.DoNotIncludeTests.class)
class ArchitectureTest {

    @ArchTest
    static final ArchRule DOMAIN_DEPENDS_ON_THE_JDK_ONLY = classes().that().resideInAPackage("..domain..").should()
            .onlyDependOnClassesThat().resideInAnyPackage("java..", "io.heimdall.gateway.domain..");

    @ArchTest
    static final ArchRule APPLICATION_DEPENDS_ON_THE_DOMAIN_ONLY = classes().that().resideInAPackage("..application..").should()
            .onlyDependOnClassesThat().resideInAnyPackage("java..", "io.heimdall.gateway.domain..", "io.heimdall.gateway.application..");

    @ArchTest
    static final ArchRule MANIFEST_READER_DEPENDS_ON_THE_DOMAIN_AND_THE_YAML_PARSER_ONLY = classes().that()
            .resideInAPackage("..watchtower..").should().onlyDependOnClassesThat().resideInAnyPackage("java..",
                    "io.heimdall.gateway.domain..", "io.heimdall.gateway.watchtower..", "com.fasterxml.jackson..",
                    "org.yaml.snakeyaml..");

    @ArchTest
    static final ArchRule ENGINE_ADAPTER_DEPENDS_ON_THE_DOMAIN_ONLY = noClasses().that().resideInAPackage("..ollama..").should()
            .dependOnClassesThat().resideInAnyPackage("..application..", "..rest..");
}
