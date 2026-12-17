package com.mas.dairy.core.domain.architecture

import com.tngtech.archunit.core.domain.JavaClasses
import com.tngtech.archunit.core.importer.ImportOption
import com.tngtech.archunit.junit.AnalyzeClasses
import com.tngtech.archunit.junit.ArchTest
import com.tngtech.archunit.lang.syntax.ArchRuleDefinition.noClasses

/**
 * Pruebas de arquitectura hexagonal: el dominio no conoce adaptadores ni frameworks.
 */
@AnalyzeClasses(packages = ["com.mas.dairy.core.domain"], importOptions = [ImportOption.DoNotIncludeTests::class])
class DomainArchitectureTest {
    @ArchTest
    fun `el dominio no depende de Android ni de librerias de datos`(classes: JavaClasses) {
        noClasses()
            .should()
            .dependOnClassesThat()
            .resideInAnyPackage(
                "android..",
                "androidx..",
                "okhttp3..",
                "retrofit2..",
                "net.zetetic..",
                "dagger..",
                "javax.inject..",
                "kotlinx.serialization.."
            ).check(classes)
    }

    @ArchTest
    fun `el modelo no depende de puertos ni casos de uso`(classes: JavaClasses) {
        noClasses()
            .that()
            .resideInAPackage("..domain.model..")
            .should()
            .dependOnClassesThat()
            .resideInAnyPackage("..domain.port..", "..domain.usecase..")
            .check(classes)
    }

    @ArchTest
    fun `los puertos no dependen de casos de uso`(classes: JavaClasses) {
        noClasses()
            .that()
            .resideInAPackage("..domain.port..")
            .should()
            .dependOnClassesThat()
            .resideInAPackage("..domain.usecase..")
            .check(classes)
    }
}
