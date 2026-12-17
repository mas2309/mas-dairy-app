import com.android.build.api.dsl.ApplicationExtension
import com.android.build.api.dsl.LibraryExtension
import com.android.build.api.dsl.Lint
import com.github.spotbugs.snom.Confidence
import com.github.spotbugs.snom.Effort
import com.github.spotbugs.snom.SpotBugsExtension
import com.github.spotbugs.snom.SpotBugsTask
import io.gitlab.arturbosch.detekt.Detekt
import io.gitlab.arturbosch.detekt.extensions.DetektExtension
import org.jlleitschuh.gradle.ktlint.KtlintExtension

plugins {
    alias(libs.plugins.android.application) apply false
    alias(libs.plugins.android.library) apply false
    alias(libs.plugins.kotlin.jvm) apply false
    alias(libs.plugins.kotlin.compose) apply false
    alias(libs.plugins.kotlin.serialization) apply false
    alias(libs.plugins.ksp) apply false
    alias(libs.plugins.hilt) apply false
    alias(libs.plugins.room) apply false
    alias(libs.plugins.spotbugs) apply false
    alias(libs.plugins.kover) apply false
    alias(libs.plugins.detekt)
    alias(libs.plugins.ktlint)
    alias(libs.plugins.dependency.check) apply false
}

// ========== CONFIGURACIÓN GLOBAL PARA TODOS LOS MÓDULOS ==========
// Igual que en mas-erp-solutions: el análisis estático vive en la raíz y se aplica a cada módulo.
// Cualquier hallazgo rompe el build (equivalente a ignoreFailures = false / maxWarnings = 0).

val ktlintVersion = libs.versions.ktlint.get()
val spotbugsVersion = libs.versions.spotbugs.get()
val findsecbugsVersion = libs.versions.findsecbugs.get()

// Android Lint: advertencias como errores, incluidas las reglas de seguridad.
fun Lint.strict(project: Project) {
    warningsAsErrors = true
    abortOnError = true
    checkReleaseBuilds = true
    checkDependencies = true
    // Avisos de "hay una versión más nueva": los maneja Dependabot, no deben romper el build.
    disable += setOf("GradleDependency", "NewerVersionAvailable", "AndroidGradlePluginVersion", "OldTargetApi")
    error += setOf("HardcodedDebugMode", "SecureRandom", "TrustAllX509TrustManager", "BadHostnameVerifier", "SetJavaScriptEnabled")
    lintConfig = project.rootProject.file("config/lint/lint.xml")
}

subprojects {
    apply(plugin = "io.gitlab.arturbosch.detekt")
    apply(plugin = "org.jlleitschuh.gradle.ktlint")
    apply(plugin = "org.owasp.dependencycheck")

    extensions.configure<DetektExtension> {
        buildUponDefaultConfig = true
        allRules = false
        parallel = true
        config.setFrom(rootProject.files("config/detekt/detekt.yml"))
        baseline = null
    }

    tasks.withType<Detekt>().configureEach {
        jvmTarget = "17"
        exclude("**/build/**", "**/generated/**")
        reports {
            html.required.set(true)
            xml.required.set(true)
            sarif.required.set(true)
            txt.required.set(false)
            md.required.set(false)
        }
    }

    plugins.withId("com.android.application") {
        extensions.configure<ApplicationExtension> { lint { strict(project) } }
    }
    plugins.withId("com.android.library") {
        extensions.configure<LibraryExtension> { lint { strict(project) } }
    }

    // --- SpotBugs + FindSecBugs (misma severidad que mas-erp-solutions: effort max, nivel medio) ---
    plugins.withId("com.github.spotbugs") {
        extensions.configure<SpotBugsExtension> {
            ignoreFailures.set(false)
            effort.set(Effort.MAX)
            reportLevel.set(Confidence.MEDIUM)
            excludeFilter.set(rootProject.file("config/spotbugs/exclude.xml"))
            toolVersion.set(spotbugsVersion)
        }
        dependencies.add("spotbugsPlugins", "com.h3xstream.findsecbugs:findsecbugs-plugin:$findsecbugsVersion")
        tasks.withType<SpotBugsTask>().configureEach {
            reports.create("html") { required.set(true) }
            reports.create("xml") { required.set(true) }
        }
    }

    // --- OWASP Dependency Check (mismo umbral que mas-erp-solutions), un reporte por módulo ---
    extensions.configure<org.owasp.dependencycheck.gradle.extension.DependencyCheckExtension> {
        failBuildOnCVSS = 7.0f
        formats = listOf("HTML", "JSON", "SARIF")
        outputDirectory.set(layout.buildDirectory.dir("reports/owasp"))
        suppressionFile = rootProject.file("config/owasp-suppressions.xml").path
        scanConfigurations = listOf("releaseRuntimeClasspath", "runtimeClasspath")
        nvd {
            apiKey = System.getenv("NVD_API_KEY")
        }
        analyzers {
            assemblyEnabled = false
            nodePackage { enabled = false }
            nodeAudit { enabled = false }
            retirejs { enabled = false }
            ossIndex { enabled = false }
        }
    }

    extensions.configure<KtlintExtension> {
        version.set(ktlintVersion)
        android.set(true)
        ignoreFailures.set(false)
        filter {
            exclude { it.file.path.contains("/build/") }
        }
    }
}
