import java.util.Properties

plugins {
    alias(libs.plugins.android.application)
    alias(libs.plugins.kotlin.android)
    id("io.realm.kotlin") version "2.3.0"
    id("com.google.devtools.ksp") version "2.0.21-1.0.27"
    id("com.google.gms.google-services")
}

val callMeBotApiKey = (project.findProperty("CALLMEBOT_API_KEY") as String?)
    ?.replace("\"", "\\\"")
    ?: ""

val localProperties = Properties().apply {
    val localFile = rootProject.file("local.properties")
    if (localFile.exists()) {
        localFile.inputStream().use { load(it) }
    }
}

val mapsApiKey = (
    (project.findProperty("MAPS_API_KEY") as String?)
        ?: localProperties.getProperty("MAPS_API_KEY")
)
    ?.replace("\"", "\\\"")
    ?: ""

android {
    namespace = "com.roxana.app"
    compileSdk = 36

    defaultConfig {
        applicationId = "com.roxana.app"
        minSdk = 26  // Android 8.0+ para mejor compatibilidad con dispositivos modernos
        targetSdk = 34
        versionCode = 1
        versionName = "1.0"
        buildConfigField("String", "CALLMEBOT_API_KEY", "\"$callMeBotApiKey\"")
        buildConfigField("String", "MAPS_API_KEY", "\"$mapsApiKey\"")
        manifestPlaceholders.put("MAPS_API_KEY", mapsApiKey)
    }

    buildTypes {
        debug {
            // Usar siempre el backend desplegado en Railway también en debug
            buildConfigField("String", "API_BASE_URL", "\"https://backend1-production-9668.up.railway.app/\"")
        }
        release {
            buildConfigField("String", "API_BASE_URL", "\"https://backend1-production-9668.up.railway.app/\"")
            isMinifyEnabled = false
            proguardFiles(
                getDefaultProguardFile("proguard-android-optimize.txt"),
                "proguard-rules.pro"
            )
        }
    }

    buildTypes {
        release {
            isMinifyEnabled = false
            proguardFiles(
                getDefaultProguardFile("proguard-android-optimize.txt"),
                "proguard-rules.pro"
            )
        }
    }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }

    kotlinOptions {
        jvmTarget = "17"
    }

    buildFeatures {
        viewBinding = true  // Habilita View Binding para trabajar con XML de forma segura
        buildConfig = true
    }
}

dependencies {
    // Core Android - Bibliotecas fundamentales de Android
    implementation(libs.androidx.core.ktx)  // Extensiones de Kotlin para Android
    implementation(libs.androidx.appcompat)  // Compatibilidad con versiones antiguas de Android
    implementation(libs.material)  // Material Design Components (botones, cards, etc.)
    implementation(libs.androidx.constraintlayout)  // Layout flexible para diseñar pantallas

    // Data Layer API - Comunicación con Wear OS
    // Esta biblioteca permite recibir datos del Galaxy Watch 6 y enviar comandos/configuración
    implementation(libs.play.services.wearable)

    // Google Maps - Para mostrar ubicación en tiempo real del usuario
    implementation(libs.play.services.maps)
    implementation(libs.play.services.location)  // Para obtener ubicación del dispositivo

    // MongoDB Realm SDK - Conexión con MongoDB Atlas (base de datos en la nube)
    // Realm nos permite sincronizar datos entre la app y la base de datos de forma automática
    implementation(libs.realm.kotlin.library.base)
    implementation(libs.kotlinx.coroutines.core)

    // Networking - Para llamadas HTTP a MongoDB Atlas o APIs REST
    // Retrofit simplifica las peticiones HTTP y convierte JSON automáticamente a objetos Kotlin
    implementation(libs.retrofit)
    implementation(libs.retrofit.converter.gson)
    implementation(libs.okhttp)
    implementation(libs.okhttp.logging.interceptor)  // Para ver logs de peticiones HTTP

    // Coroutines - Programación asíncrona para no bloquear la UI
    // Las coroutines nos permiten hacer operaciones largas (red, base de datos) sin congelar la app
    implementation(libs.kotlinx.coroutines.android)
    implementation(libs.kotlinx.coroutines.play.services)

    // ViewModel y LiveData - Para manejar el estado de la UI siguiendo arquitectura MVVM
    // ViewModel sobrevive a cambios de configuración (rotación de pantalla, etc.)
    implementation(libs.androidx.lifecycle.viewmodel.ktx)
    implementation(libs.androidx.lifecycle.livedata.ktx)
    implementation(libs.androidx.lifecycle.runtime.ktx)
    
    // Activity KTX - Extensiones de Kotlin para Activities (incluye viewModels())
    implementation(libs.androidx.activity)

    // SharedPreferences seguro - Para guardar datos sensibles encriptados localmente
    // Útil para tokens de sesión, configuración del usuario, etc.
    implementation(libs.androidx.security.crypto)

    // MPAndroidChart - Librería para gráficos de tendencias de frecuencia cardíaca
    implementation(libs.mp.android.chart)

    // Glide - Para cargar y mostrar imágenes (foto de perfil)
    implementation(libs.glide)

    // PolyUtil para decodificar polilíneas de Google Directions API
    implementation("com.google.maps.android:android-maps-utils:3.8.2")


    // Testing - Bibliotecas para pruebas unitarias e instrumentadas
    testImplementation(libs.junit)
    androidTestImplementation(libs.androidx.junit)
    androidTestImplementation(libs.androidx.espresso.core)

    // Google Places - Para el autocompletado de direcciones
    implementation("com.google.android.libraries.places:places:3.3.0")

    // Firebase Auth - Para autenticacion y recuperacion de contrasena
    implementation(platform("com.google.firebase:firebase-bom:34.11.0"))
    implementation("com.google.firebase:firebase-auth")
}