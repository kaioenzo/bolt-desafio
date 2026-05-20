package com.bolt.desafio.architecture

import com.tngtech.archunit.core.domain.JavaClasses
import com.tngtech.archunit.core.importer.ClassFileImporter
import com.tngtech.archunit.core.importer.ImportOption
import com.tngtech.archunit.lang.syntax.ArchRuleDefinition.noClasses
import org.junit.jupiter.api.Test
import org.springframework.data.jpa.repository.JpaRepository

class HexagonalArchitectureTest {
    private val importedClasses: JavaClasses = ClassFileImporter()
        .withImportOption(ImportOption.DoNotIncludeTests())
        .importPackages("com.bolt.desafio")

    @Test
    fun applicationMustNotDependOnAdaptersOrSpringDataRepositories() {
        noClasses()
            .that().resideInAPackage("..application..")
            .should().dependOnClassesThat().resideInAPackage("..adapter..")
            .orShould().dependOnClassesThat().areAssignableTo(JpaRepository::class.java)
            .check(importedClasses)
    }

    @Test
    fun domainMustNotDependOnApplicationOrAdapters() {
        noClasses()
            .that().resideInAPackage("..domain..")
            .should().dependOnClassesThat().resideInAnyPackage("..application..", "..adapter..")
            .check(importedClasses)
    }
}
