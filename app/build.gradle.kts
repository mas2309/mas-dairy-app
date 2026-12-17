plugins {
    alias(libs.plugins.android.application)
    alias(libs.plugins.kotlin.compose)
    alias(libs.plugins.ksp)
    alias(libs.plugins.hilt)
}

// Valores por entorno. Se pasan con -P o en ~/.gradle/gradle.properties, nunca en el repo:
//   dairy.apiBaseUrl=https://api.dominio/
//   dairy.certPins=sha256/AAA...=,sha256/BBB...=   (actual + respaldo)
val apiBaseUrl = providers.gradleProperty("dairy.apiBaseUrl").orElse("https://api.staging.invalid/")
val certPins = providers.gradleProperty("dairy.certPins").orElse("")

android {
    namespace = "com.mas.dairy.app"
    compileSdk {
        version = release(37) { minorApiLevel = 1 }
    }

    defaultConfig {
        applicationId = "com.mas.dairy"
        minSdk = 26
        targetSdk = 37
        versionCode = 1
        versionName = "0.1.0"
        testInstrumentationRunner = "androidx.test.runner.AndroidJUnitRunner"

        buildConfigField("String", "API_BASE_URL", "\"${apiBaseUrl.get()}\"")
        buildConfigField("String", "CERT_PINS", "\"${certPins.get()}\"")
    }

    signingConfigs {
        // La firma de release solo existe en CI: la clave viene de secretos protegidos del entorno "release".
        create("release") {
            val keystorePath = System.getenv("DAIRY_KEYSTORE_PATH")
            if (keystorePath != null) {
                storeFile = file(keystorePath)
                storePassword = System.getenv("DAIRY_KEYSTORE_PASSWORD")
                keyAlias = System.getenv("DAIRY_KEY_ALIAS")
                keyPassword = System.getenv("DAIRY_KEY_PASSWORD")
            }
        }
    }

    buildTypes {
        debug {
            applicationIdSuffix = ".debug"
            // En debug se usa el servidor de autenticación simulado mientras el backend no está listo.
            buildConfigField("boolean", "USE_FAKE_AUTH", "true")
        }
        release {
            isMinifyEnabled = true
            isShrinkResources = true
            proguardFiles(getDefaultProguardFile("proguard-android-optimize.txt"), "proguard-rules.pro")
            buildConfigField("boolean", "USE_FAKE_AUTH", "false")
            if (System.getenv("DAIRY_KEYSTORE_PATH") != null) {
                signingConfig = signingConfigs.getByName("release")
            }
        }
    }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }

    buildFeatures {
        compose = true
        buildConfig = true
    }

    packaging {
        resources.excludes += setOf("/META-INF/{AL2.0,LGPL2.1}", "DebugProbesKt.bin")
    }
}

// Un release sin pines de certificado (actual + respaldo) no se puede construir.
val verifyReleasePins = tasks.register("verifyReleasePins") {
    group = "verification"
    description = "Falla si el release no tiene al menos dos pines de certificado."
    val pins = certPins
    doLast {
        val count = pins.get().split(',').count { it.trim().startsWith("sha256/") }
        check(count >= 2) { "Define dairy.certPins con el pin actual y uno de respaldo (formato sha256/...)" }
    }
}
tasks.matching { it.name == "assembleRelease" || it.name == "bundleRelease" }.configureEach {
    dependsOn(verifyReleasePins)
}

dependencies {
    implementation(project(":core:domain"))
    implementation(project(":core:data"))
    implementation(project(":core:ui"))
    implementation(project(":feature:login"))

    implementation(libs.androidx.core.ktx)
    implementation(libs.androidx.activity.compose)
    implementation(libs.androidx.lifecycle.runtime.compose)
    implementation(libs.androidx.lifecycle.viewmodel.compose)
    implementation(libs.androidx.hilt.viewmodel.compose)
    implementation(libs.androidx.work.runtime)
    implementation(libs.androidx.hilt.work)
    ksp(libs.androidx.hilt.compiler)
    implementation(libs.hilt.android)
    ksp(libs.hilt.compiler)
}
