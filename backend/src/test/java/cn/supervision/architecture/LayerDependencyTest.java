package cn.supervision.architecture;

import static com.tngtech.archunit.lang.syntax.ArchRuleDefinition.classes;
import static com.tngtech.archunit.lang.syntax.ArchRuleDefinition.noClasses;

import com.tngtech.archunit.core.importer.ImportOption;
import com.tngtech.archunit.junit.AnalyzeClasses;
import com.tngtech.archunit.junit.ArchTest;
import com.tngtech.archunit.lang.ArchRule;

@AnalyzeClasses(packages = "cn.supervision", importOptions = ImportOption.DoNotIncludeTests.class)
class LayerDependencyTest {
    @ArchTest
    static final ArchRule domainIsFrameworkIndependent =
        classes().that().resideInAPackage("..domain..")
            .should().onlyDependOnClassesThat()
            .resideInAnyPackage("java..", "cn.supervision.domain..");

    @ArchTest
    static final ArchRule applicationHasNoAdapterDependency =
        noClasses().that().resideInAPackage("..application..")
            .should().dependOnClassesThat()
            .resideInAnyPackage("..infrastructure..", "..api..", "..config..", "..bootstrap..");

    @ArchTest
    static final ArchRule controllersOnlyUseUseCasePortsAndDtos =
        noClasses().that().resideInAPackage("..api.controller..")
            .should().dependOnClassesThat()
            .resideInAnyPackage("..infrastructure..", "..domain.port..", "..domain.service..",
                "..domain.model..", "..application.service..", "org.springframework.jdbc..");

    @ArchTest
    static final ArchRule apiHasNoPersistenceDependency =
        noClasses().that().resideInAPackage("..api..")
            .should().dependOnClassesThat()
            .resideInAnyPackage("..infrastructure..", "..domain.port..", "..domain.model..",
                "..domain.service..", "org.springframework.jdbc..");

    @ArchTest
    static final ArchRule applicationPortsDoNotExposeDomainModels =
        noClasses().that().resideInAPackage("..application.port..")
            .should().dependOnClassesThat().resideInAPackage("..domain.model..");

    @ArchTest
    static final ArchRule applicationDtosDoNotExposeDomainModels =
        noClasses().that().resideInAPackage("..application.dto..")
            .should().dependOnClassesThat().resideInAPackage("..domain.model..");

    @ArchTest
    static final ArchRule applicationCommandsDoNotExposeDomainModels =
        noClasses().that().resideInAPackage("..application.command..")
            .should().dependOnClassesThat().resideInAPackage("..domain.model..");

    @ArchTest
    static final ArchRule infrastructureHasNoUseCaseDependency =
        noClasses().that().resideInAPackage("..infrastructure..")
            .should().dependOnClassesThat()
            .resideInAnyPackage("..application..", "..api..", "..bootstrap..");

    @ArchTest
    static final ArchRule bootstrapHasNoAdapterDependency =
        noClasses().that().resideInAPackage("..bootstrap..")
            .should().dependOnClassesThat()
            .resideInAnyPackage("..infrastructure..", "..api..");

    @ArchTest
    static final ArchRule jdbcLivesOnlyInPersistenceAdapters =
        noClasses().that().resideOutsideOfPackage("..infrastructure.persistence..")
            .should().dependOnClassesThat().resideInAPackage("org.springframework.jdbc..");
}
