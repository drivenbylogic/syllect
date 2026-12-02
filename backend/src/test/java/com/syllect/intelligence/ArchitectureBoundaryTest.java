package com.syllect.intelligence;

import static com.tngtech.archunit.lang.syntax.ArchRuleDefinition.noClasses;
import static com.tngtech.archunit.lang.syntax.ArchRuleDefinition.noMethods;

import com.tngtech.archunit.base.DescribedPredicate;
import com.tngtech.archunit.core.domain.JavaClass;
import com.tngtech.archunit.core.domain.JavaClasses;
import com.tngtech.archunit.core.importer.ClassFileImporter;
import com.tngtech.archunit.core.importer.ImportOption;
import jakarta.persistence.Entity;
import org.junit.jupiter.api.Test;

class ArchitectureBoundaryTest {

    private static final JavaClasses CLASSES = new ClassFileImporter()
            .withImportOption(ImportOption.Predefined.DO_NOT_INCLUDE_TESTS)
            .importPackages("com.syllect.intelligence");

    @Test
    void apiControllersMustNotReturnJpaEntitiesDirectly() {
        DescribedPredicate<JavaClass> jpaEntity = DescribedPredicate.describe(
                "annotated with @Entity",
                javaClass -> javaClass.isAnnotatedWith(Entity.class));

        noMethods()
                .that().areDeclaredInClassesThat().resideInAPackage("..api..")
                .and().areDeclaredInClassesThat().haveSimpleNameEndingWith("Controller")
                .and().arePublic()
                .should().haveRawReturnType(jpaEntity)
                .check(CLASSES);
    }

    @Test
    void platformWorkflowMustNotDependOnApiControllers() {
        noClasses()
                .that().resideInAPackage("..platform.workflow..")
                .should().dependOnClassesThat().resideInAPackage("..api..")
                .check(CLASSES);
    }

    @Test
    void outcomeModulesMustNotDependOnApiControllers() {
        noClasses()
                .that().resideInAPackage("..outcome..")
                .should().dependOnClassesThat().resideInAPackage("..api..")
                .check(CLASSES);
    }
}
