import java.util.Properties

plugins {
    alias(libs.plugins.android.application)
}

// Datos del correo de Gmail para "Recuperar contraseña". Se leen de local.properties,
// que NO se sube a GitHub (está en .gitignore), y pasan a la clase BuildConfig.
val propiedadesLocales = Properties().apply {
    val archivo = rootProject.file("local.properties")
    if (archivo.exists()) archivo.inputStream().use { load(it) }
}
// Al compilar se pueden cambiar con -PMAIL_USER= -PMAIL_APP_PASSWORD= (vacíos = APK de entrega sin el correo)
fun datoCorreo(clave: String): String {
    val leido = providers.gradleProperty(clave).orNull ?: propiedadesLocales.getProperty(clave, "")
    val valor = leido.replace(" ", "") // la contraseña de Google viene con espacios
    return "\"" + valor.replace("\\", "\\\\").replace("\"", "\\\"") + "\""
}

android {
    namespace = "com.example.rios_iker_losrizos"
    compileSdk {
        version = release(36) {
            minorApiLevel = 1
        }
    }

    defaultConfig {
        applicationId = "com.example.rios_iker_losrizos"
        minSdk = 24
        targetSdk = 36
        versionCode = 1
        versionName = "1.0"

        testInstrumentationRunner = "androidx.test.runner.AndroidJUnitRunner"

        buildConfigField("String", "MAIL_USER", datoCorreo("MAIL_USER"))
        buildConfigField("String", "MAIL_APP_PASSWORD", datoCorreo("MAIL_APP_PASSWORD"))
        // Dirección de la API (por ejemplo https://losrizos-api.onrender.com). Vacía = solo SQLite
        // (también se puede pasar al compilar con -PAPI_URL=... para probar)
        val apiUrl = providers.gradleProperty("API_URL").orNull ?: propiedadesLocales.getProperty("API_URL", "")
        buildConfigField("String", "API_URL", "\"" + apiUrl.trim() + "\"")
    }

    buildFeatures {
        buildConfig = true
    }

    // Las dos librerías de JavaMail traen los mismos archivos de licencia
    packaging {
        resources {
            excludes += setOf("META-INF/LICENSE.md", "META-INF/NOTICE.md")
        }
    }

    buildTypes {
        release {
            optimization {
                enable = false
            }
        }
    }
    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_11
        targetCompatibility = JavaVersion.VERSION_11
    }
}

dependencies {
    implementation(libs.activity.ktx)
    implementation(libs.appcompat)
    implementation(libs.constraintlayout)
    implementation(libs.material)
    // JavaMail para Android: envío de correos por SMTP (Gmail)
    implementation(libs.android.mail)
    implementation(libs.android.activation)
    testImplementation(libs.junit)
    androidTestImplementation(libs.espresso.core)
    androidTestImplementation(libs.ext.junit)
}
// Avisa al compilar de cualquier código obsoleto o inseguro (para no dejar warnings)
tasks.withType<JavaCompile>().configureEach {
    options.compilerArgs.addAll(listOf("-Xlint:deprecation", "-Xlint:unchecked"))
}
