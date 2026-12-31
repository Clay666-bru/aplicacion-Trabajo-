import java.util.Properties

// Datos que no se suben al repositorio (local.properties está en .gitignore)
val propiedadesLocales = Properties().apply {
    rootProject.file("local.properties").takeIf { it.exists() }?.inputStream()?.use { load(it) }
}

/** Busca primero en -Pclave=valor (sirve para pruebas) y luego en local.properties. */
fun propiedad(clave: String, porDefecto: String = ""): String =
    (project.findProperty(clave) as String?) ?: propiedadesLocales.getProperty(clave, porDefecto)

/** Lee un dato de app/google-services.json, el archivo que se descarga de la consola de Firebase. */
fun deGoogleServices(campo: String): String = file("google-services.json").takeIf { it.exists() }
    ?.let { Regex("\"$campo\"\\s*:\\s*\"([^\"]+)\"").find(it.readText())?.groupValues?.get(1) }
    .orEmpty()

/** Cuenta única del taller en Firebase Authentication. Su contraseña es el PIN; en la app nunca se ve. */
fun cuentaTaller(): String = propiedad("firebase.cuenta").ifBlank {
    deGoogleServices("project_id").let { if (it.isBlank()) "" else "tecnicos@$it.firebaseapp.com" }
}

plugins {
    alias(libs.plugins.android.application)
}

android {
    namespace = "com.example.tallerelectricojesusarechiga"
    compileSdk {
        version = release(37)
    }

    defaultConfig {
        applicationId = "com.example.tallerelectricojesusarechiga"
        minSdk = 24
        targetSdk = 37
        versionCode = 3
        versionName = "2.1"

        testInstrumentationRunner = "androidx.test.runner.AndroidJUnitRunner"

        // URL de Firebase Realtime Database: local.properties -> firebase.url=https://TU-BASE.firebaseio.com
        resValue("string", "firebase_url", propiedad("firebase.url"))
        // Clave de API: app/google-services.json (Configuración del proyecto > General) o firebase.apikey=...
        resValue("string", "firebase_api_key", propiedad("firebase.apikey").ifBlank { deGoogleServices("current_key") })
        // Cuenta del taller: firebase.cuenta=... o, si no está, tecnicos@ID-DEL-PROYECTO.firebaseapp.com
        resValue("string", "firebase_cuenta", cuentaTaller())
        // Servidores de Firebase Authentication; sólo se cambian para probar con el emulador local
        resValue("string", "firebase_identidad_url", propiedad("firebase.identidad", "https://identitytoolkit.googleapis.com"))
        resValue("string", "firebase_token_url", propiedad("firebase.token", "https://securetoken.googleapis.com"))
    }

    buildTypes {
        release {
            // Misma firma que las versiones ya instaladas, para poder actualizar sin desinstalar.
            // La versión release no es depurable: nadie puede sacar datos por cable USB.
            signingConfig = signingConfigs.getByName("debug")
            optimization {
                enable = true
            }
        }
    }
    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_11
        targetCompatibility = JavaVersion.VERSION_11
    }
    buildFeatures {
        viewBinding = true
        resValues = true
    }
}

dependencies {
    implementation(libs.androidx.core.ktx)
    implementation(libs.androidx.appcompat)
    implementation(libs.androidx.activity.ktx)
    implementation(libs.androidx.lifecycle.runtime.ktx)
    implementation(libs.material)
    implementation(libs.androidx.recyclerview)
    implementation(libs.androidx.swiperefreshlayout)
    implementation(libs.androidx.work.runtime.ktx)
    implementation(libs.androidx.exifinterface)
    implementation(libs.androidx.biometric)
    testImplementation(libs.junit)
    androidTestImplementation(libs.androidx.espresso.core)
    androidTestImplementation(libs.androidx.junit)
}
