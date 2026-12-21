plugins {
    alias(libs.plugins.androidApplication)
    alias(libs.plugins.composeCompiler)
    alias(libs.plugins.kotlin.serialization)
    alias(libs.plugins.ksp)
}

android {
    namespace = "es.ulpgc.pamn.dominio"
    compileSdk {
        version = release(37)
    }

    defaultConfig {
        applicationId = "es.ulpgc.pamn.dominio"
        // Mismo valor que los módulos multiplataforma (gradle/libs.versions.toml): deben coincidir.
        minSdk = libs.versions.android.minSdk.get().toInt()
        targetSdk = 37
        versionCode = 2
        versionName = "1.1.0"

        testInstrumentationRunner = "androidx.test.runner.AndroidJUnitRunner"
    }

    // El servidor según la variante (Build Variants en Android Studio). La app lo lee de BuildConfig.BASE_URL.
    // - debug: el backend local, a través de «adb reverse tcp:7070 tcp:7070» (gradus.sh / gradus.ps1).
    // - release: el desplegado en Render (para la demo o para probarla sin el ordenador).
    buildTypes {
        debug {
            buildConfigField("String", "BASE_URL", "\"http://localhost:7070\"")
        }
        release {
            buildConfigField("String", "BASE_URL", "\"https://gradus-backend-7xfh.onrender.com\"")
            // Firmada con la clave de pruebas (la de debug) para poder instalarla en el emulador o en un
            // móvil. No sirve para publicar en Google Play: para eso haría falta una clave propia.
            signingConfig = signingConfigs.getByName("debug")
            // Sin optimizar (R8): con «enable = true» y este packageScope la app se cerraba al abrir
            // (IllegalAccessError entre una clase de Room y una de Kotlin). Para la demo no hace falta.
            optimization {
                enable = false
                packageScope = setOf("androidx.**", "kotlin.**", "kotlinx.**")
            }
        }
    }
    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_11
        targetCompatibility = JavaVersion.VERSION_11
    }
    buildFeatures {
        compose = true
        buildConfig = true
    }
}

ksp {
    // Esquema de Room congelado (tarea 14, C-4): exporta cada versión en JSON para futuras migraciones.
    arg("room.schemaLocation", "$projectDir/schemas")
}

dependencies {
    // Lógica en Kotlin puro (validaciones, formularios, modelo): compartible con iOS.
    implementation(project(":sharedLogic"))

    // Base de datos del móvil (Room): progreso por cuenta, copias locales y notas con cámara.
    // room-compiler no va en la app: KSP lo usa al compilar para generar el código.
    implementation(libs.androidx.room.runtime)
    implementation(libs.androidx.room.ktx)
    ksp(libs.androidx.room.compiler)

    // Cámara (notas-camara.md, decisión T): core (la API), camera2 (la implementación en Android),
    // lifecycle (se enciende y apaga con la pantalla) y view (la vista previa y el controlador).
    implementation(libs.androidx.camera.core)
    implementation(libs.androidx.camera.camera2)
    implementation(libs.androidx.camera.lifecycle)
    implementation(libs.androidx.camera.view)

    implementation(platform(libs.androidx.compose.bom))
    implementation(libs.androidx.activity.compose)
    implementation(libs.androidx.compose.material3)
    implementation(libs.androidx.compose.ui)
    implementation(libs.androidx.compose.ui.graphics)
    implementation(libs.androidx.compose.ui.tooling.preview)
    implementation(libs.androidx.core.ktx)
    implementation(libs.androidx.lifecycle.runtime.ktx)
    implementation(libs.androidx.lifecycle.runtime.compose)
    implementation(libs.androidx.lifecycle.viewmodel.compose)
    implementation(libs.androidx.navigation.compose)
    // DataStore tipado: la sesión guardada, cifrada.
    implementation(libs.androidx.datastore)
    // WorkManager: sincronización del progreso en segundo plano.
    implementation(libs.androidx.work.runtime)
    testImplementation(libs.junit)
    testImplementation(libs.kotlinx.coroutines.test)
    testImplementation(libs.kotlinx.serialization.json)
    androidTestImplementation(platform(libs.androidx.compose.bom))
    androidTestImplementation(libs.androidx.compose.ui.test.junit4)
    androidTestImplementation(libs.androidx.espresso.core)
    androidTestImplementation(libs.androidx.junit)
    androidTestImplementation(libs.kotlinx.coroutines.test)
    androidTestImplementation(libs.androidx.work.testing)
    debugImplementation(libs.androidx.compose.ui.test.manifest)
    debugImplementation(libs.androidx.compose.ui.tooling)
}