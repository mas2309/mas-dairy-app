plugins {
    alias(libs.plugins.kotlin.jvm)
    alias(libs.plugins.spotbugs)
    alias(libs.plugins.kover)
}

// Módulo de dominio: Kotlin/JVM puro. No puede depender de Android, Room, OkHttp ni Hilt.
// La regla se verifica en compilación (no hay SDK de Android aquí), con ArchUnit y con
// la tarea verifyDomainDependencies.

// Compila con JDK 21 (como mas-erp-solutions) pero genera bytecode 17 para que Android lo consuma.
java {
    toolchain.languageVersion.set(JavaLanguageVersion.of(21))
    sourceCompatibility = JavaVersion.VERSION_17
    targetCompatibility = JavaVersion.VERSION_17
}

kotlin {
    compilerOptions {
        jvmTarget.set(org.jetbrains.kotlin.gradle.dsl.JvmTarget.JVM_17)
        allWarningsAsErrors.set(true)
    }
}

dependencies {
    implementation(libs.kotlinx.coroutines.core)

    testImplementation(platform(libs.junit.bom))
    testImplementation(libs.junit.jupiter)
    testRuntimeOnly(libs.junit.platform.launcher)
    testImplementation(libs.kotlinx.coroutines.test)
    testImplementation(libs.archunit)
    testImplementation(libs.turbine)
}

tasks.test {
    useJUnitPlatform()
}

tasks.named<com.github.spotbugs.snom.SpotBugsTask>("spotbugsTest") {
    enabled = false
}

kover {
    reports {
        verify {
            rule("Cobertura mínima del dominio y casos de uso") {
                minBound(80)
            }
        }
    }
}

// Lista blanca de dependencias del dominio. Si alguien agrega una librería de Android o de
// datos, el build falla aquí antes de llegar a revisión.
val allowedDomainGroups = setOf("org.jetbrains.kotlin", "org.jetbrains.kotlinx", "org.jetbrains")

val verifyDomainDependencies = tasks.register("verifyDomainDependencies") {
    group = "verification"
    description = "Falla si core/domain depende de algo fuera de la lista blanca."
    val runtime = configurations.named("runtimeClasspath")
    inputs.files(runtime)
    doLast {
        val offending = runtime.get().incoming.resolutionResult.allComponents
            .map { it.id }
            .filterIsInstance<org.gradle.api.artifacts.component.ModuleComponentIdentifier>()
            .filter { it.group !in allowedDomainGroups }
            .map { "${it.group}:${it.module}" }
        check(offending.isEmpty()) {
            "core/domain solo puede depender de Kotlin y kotlinx. Dependencias no permitidas: $offending"
        }
    }
}

tasks.named("check") {
    dependsOn(verifyDomainDependencies)
}
