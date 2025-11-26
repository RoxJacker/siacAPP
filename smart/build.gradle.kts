plugins {
    alias(libs.plugins.android.application)
    alias(libs.plugins.kotlin.android)
    alias(libs.plugins.kotlin.compose)
}

android {
    namespace = "com.roxana.app"
    compileSdk = 36

    defaultConfig {
        applicationId = "com.roxana.app"
        minSdk = 30  // Wear OS 3.0+ (Galaxy Watch 6 usa Wear OS 4)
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
        compose = true
    }

    // NO incluimos composeOptions porque el plugin kotlin.compose lo maneja automáticamente
}

dependencies {
    // Wear OS Core - Biblioteca base para aplicaciones Wear OS
    implementation(libs.androidx.wear)

    // Compose para Wear OS - Interfaz de usuario del reloj
    // Estos son componentes especiales de Compose diseñados para pantallas circulares y pequeñas
    implementation(libs.androidx.compose.material)  // Componentes Material para Wear
    implementation(libs.androidx.compose.foundation)  // Componentes base de Compose para Wear
    implementation(libs.androidx.compose.navigation)  // Navegación entre pantallas en el reloj

    // Compose básico de Android usando el BOM (Bill of Materials)
    // El BOM asegura que todas las dependencias de Compose sean compatibles entre sí
    implementation(platform(libs.androidx.compose.bom))
    implementation(libs.androidx.compose.ui)
    implementation(libs.androidx.compose.ui.tooling.preview)
    implementation(libs.androidx.activity.compose)

    // Data Layer API - CRÍTICO para comunicación con el teléfono
    // Esta biblioteca permite enviar mensajes y sincronizar datos entre el reloj y el teléfono
    implementation(libs.play.services.wearable)

    // Health Services - Para leer sensores del Galaxy Watch 6
    // Esta API nos da acceso a HR (frecuencia cardíaca) y acelerómetro de forma optimizada
    implementation(libs.androidx.health.services.client)

    // Permisos y sensores - Para solicitar permisos en Compose de forma elegante
    implementation(libs.accompanist.permissions)

    // Location - GPS del reloj para obtener ubicación del usuario
    implementation(libs.play.services.location)

    // Coroutines - Programación asíncrona para no bloquear la UI
    // Esencial para leer sensores, enviar datos al teléfono, y obtener ubicación
    implementation(libs.kotlinx.coroutines.android)
    implementation(libs.kotlinx.coroutines.play.services)

    // ViewModel y Lifecycle - Para manejar el estado de la UI de forma robusta
    implementation(libs.androidx.lifecycle.runtime.ktx)
    implementation(libs.androidx.lifecycle.viewmodel.compose)

    // Splash screen - Pantalla de inicio mientras carga la app
    implementation(libs.androidx.core.splashscreen)

    // Para debugging - Herramientas de desarrollo que solo se incluyen en builds de depuración
    debugImplementation(libs.androidx.compose.ui.tooling)


    // ViewModel en Compose
    implementation("androidx.lifecycle:lifecycle-viewmodel-compose:2.8.7")
    implementation("androidx.lifecycle:lifecycle-runtime-compose:2.8.7")

}