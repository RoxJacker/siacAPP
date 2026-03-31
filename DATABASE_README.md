# 📊 Base de Datos Realm - Guía de Uso

## ✅ ¿Qué es Realm?

**Realm** es una base de datos **móvil, rápida y fácil de usar** perfecta para tu app Android. Es **mucho mejor que MySQL** para móviles porque:

- ✨ **10x más rápida** que SQLite
- 🔄 **Actualizaciones automáticas** en tiempo real
- 💾 **Sin SQL** - usas objetos Kotlin directamente
- ☁️ **Sincronización en la nube** con MongoDB Atlas (opcional)
- 🔋 **Bajo consumo de batería**

## 🚀 Configuración Completa

### 1️⃣ Ya está configurado ✅

Tu `build.gradle.kts` ya tiene todo lo necesario. Solo sincroniza el proyecto:
```
File → Sync Project with Gradle Files
```

### 2️⃣ La app inicializa Realm automáticamente ✅

La clase `SIACApplication.kt` ya inicializa Realm cuando la app arranca.

## 📝 Cómo Usar la Base de Datos

### Guardar Datos de Frecuencia Cardíaca

```kotlin
// En tu Activity o Fragment:
class MainActivity : AppCompatActivity() {
    
    private val viewModel: HeartRateViewModel by viewModels()
    
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        
        // Cuando recibas datos del Galaxy Watch:
        val heartRate = 75 // BPM del sensor
        
        viewModel.saveHeartRate(
            heartRate = heartRate,
            userId = "user123",
            deviceType = "watch",
            activityType = "running",
            notes = "Entrenamiento matutino"
        )
    }
}
```

### Leer Datos en Tiempo Real

```kotlin
class MainActivity : AppCompatActivity() {
    
    private val viewModel: HeartRateViewModel by viewModels()
    
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        
        // Observar cambios en tiempo real
        lifecycleScope.launch {
            viewModel.todayHeartRates.collect { heartRates ->
                // Se ejecuta automáticamente cuando hay cambios
                println("Total mediciones hoy: ${heartRates.size}")
                
                // Actualizar tu RecyclerView o gráfico aquí
                adapter.submitList(heartRates)
            }
        }
    }
}
```

### Obtener Promedio del Día

```kotlin
viewModel.getTodayAverage { average ->
    textViewAverage.text = "$average BPM"
}
```

### Buscar por Rango de Fechas

```kotlin
val startTime = System.currentTimeMillis() - (7 * 24 * 60 * 60 * 1000L) // Hace 7 días
val endTime = System.currentTimeMillis() // Ahora

lifecycleScope.launch {
    viewModel.getHeartRatesInRange(startTime, endTime).collect { heartRates ->
        // Muestra datos de la última semana
        updateChart(heartRates)
    }
}
```

## 📂 Estructura de Archivos Creados

```
app/src/main/java/com/roxana/app/
├── database/
│   ├── RealmDatabase.kt                    # Configuración de la BD
│   ├── models/
│   │   ├── HeartRateData.kt               # Modelo de frecuencia cardíaca
│   │   └── UserProfile.kt                 # Modelo de perfil de usuario
│   └── repository/
│       ├── HeartRateRepository.kt         # Operaciones de BD
│       └── UserRepository.kt              # Operaciones de usuario
├── ui/
│   ├── viewmodel/
│   │   └── HeartRateViewModel.kt          # ViewModel para UI
│   └── ExampleUsageActivity.kt            # Ejemplos de uso
└── SIACApplication.kt                      # Inicialización de la app
```

## 🎯 Modelos de Datos

### HeartRateData
Almacena cada medición de frecuencia cardíaca:
- **heartRate**: BPM (latidos por minuto)
- **timestamp**: Fecha y hora de la medición
- **userId**: ID del usuario
- **deviceType**: "watch" o "phone"
- **activityType**: "running", "walking", "resting", etc.
- **notes**: Notas opcionales

### UserProfile
Almacena el perfil del usuario:
- **name**: Nombre completo
- **email**: Correo electrónico
- **age**: Edad
- **weight**: Peso en kg
- **height**: Altura en cm
- **gender**: "male", "female", "other"
- **targetHeartRate**: BPM objetivo

## 🔍 Consultas Disponibles

### HeartRateRepository

```kotlin
// Guardar nueva medición
repository.saveHeartRate(heartRate, userId, deviceType, activityType, notes)

// Obtener todas las mediciones (Flow que se actualiza automáticamente)
repository.getAllHeartRates()

// Obtener mediciones de hoy
repository.getTodayHeartRates()

// Obtener mediciones de un rango
repository.getHeartRatesInRange(startTime, endTime)

// Obtener promedio del día
repository.getTodayAverageHeartRate()

// Eliminar medición por ID
repository.deleteHeartRate(id)

// Eliminar todas las mediciones
repository.deleteAllHeartRates()

// Eliminar registros antiguos (más de X días)
repository.deleteOldRecords(daysToKeep = 30)
```

### UserRepository

```kotlin
// Guardar/actualizar perfil
repository.saveUserProfile(name, email, age, weight, height, gender, targetHeartRate)

// Obtener perfil (Flow)
repository.getUserProfile()

// Obtener perfil (síncrono)
repository.getUserProfileSync()

// Eliminar perfil
repository.deleteUserProfile()
```

## 💡 Ventajas vs MySQL

| Característica | Realm | MySQL |
|---------------|-------|-------|
| Velocidad | ⚡ 10x más rápido | 🐢 Lento en móviles |
| Configuración | ✅ Simple | ❌ Compleja (servidor) |
| Sincronización | ✅ Automática | ❌ Manual |
| Consultas | ✅ Objetos Kotlin | ❌ SQL strings |
| Sin conexión | ✅ Funciona offline | ❌ Requiere conexión |
| Batería | ✅ Bajo consumo | ❌ Alto consumo |

## 🌐 Sincronización con la Nube (Opcional)

Si en el futuro quieres sincronizar con MongoDB Atlas:

1. Crea una cuenta en [MongoDB Atlas](https://www.mongodb.com/cloud/atlas)
2. Configura MongoDB App Services
3. Actualiza `RealmDatabase.kt` con tu App ID

## 🛠️ Mantenimiento

### Limpiar datos antiguos automáticamente
```kotlin
// Ejecutar cada vez que la app inicie
viewModel.cleanOldRecords(daysToKeep = 30)
```

### Ver la base de datos
Usa la herramienta **Realm Studio** para inspeccionar tu BD:
- Descarga: [realm.io/realm-studio](https://www.mongodb.com/docs/realm-studio/)
- Ubicación del archivo: `/data/data/com.roxana.app/files/siac_database.realm`

## 📖 Documentación Oficial

- [Realm Kotlin SDK](https://www.mongodb.com/docs/realm/sdk/kotlin/)
- [Ejemplos de código](https://github.com/realm/realm-kotlin-samples)

## 🆘 Soporte

Si tienes dudas, pregúntame y te ayudo a:
- Crear consultas personalizadas
- Optimizar el rendimiento
- Implementar sincronización en la nube
- Migrar datos existentes

---

**¡Tu base de datos está lista para usar!** 🎉
