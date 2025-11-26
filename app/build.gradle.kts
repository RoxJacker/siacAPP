plugins {
    alias(libs.plugins.android.application)
    alias(libs.plugins.kotlin.android)
    id("io.realm.kotlin") version "2.3.0"

}

android {
    namespace = "com.roxana.app"
    compileSdk = 36

    defaultConfig {
        applicationId = "com.roxana.app"
        minSdk = 26  // Android 8.0+ para mejor compatibilidad con dispositivos modernos
        targetSdk = 34
        versionCode = 1
        versionName = "1.0"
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

    // SharedPreferences seguro - Para guardar datos sensibles encriptados localmente
    // Útil para tokens de sesión, configuración del usuario, etc.
    implementation(libs.androidx.security.crypto)

    // Testing - Bibliotecas para pruebas unitarias e instrumentadas
    testImplementation(libs.junit)
    androidTestImplementation(libs.androidx.junit)
    androidTestImplementation(libs.androidx.espresso.core)
}