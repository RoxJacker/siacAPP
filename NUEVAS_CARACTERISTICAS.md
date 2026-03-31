# 🚗 **NUEVAS CARACTERÍSTICAS DE SIAC - GUÍA DE IMPLEMENTACIÓN**

## Sistema Inteligente de Asistencia en Conducción

Este documento explica las 4 nuevas características implementadas para convertir SIAC en una app profesional de asistencia al conductor.

---

## ✅ **1. DETECCIÓN AUTOMÁTICA DE CONDUCCIÓN**

### ¿Qué hace?
Detecta automáticamente cuando el usuario está conduciendo basándose en la velocidad GPS (>20 km/h sostenida) y activa el monitoreo sin intervención manual.

### Archivos creados:
- `DrivingDetectionService.kt` - Servicio en segundo plano que monitorea ubicación GPS

### ¿Cómo funciona?
1. El servicio monitorea constantemente la ubicación GPS
2. Cuando detecta velocidad > 20 km/h de forma sostenida (3 lecturas consecutivas), determina que estás conduciendo
3. Envía un broadcast `ACTION_DRIVING_STARTED` para que la app active el monitoreo de BPM
4. Cuando la velocidad baja < 5 km/h, envía `ACTION_DRIVING_STOPPED` y guarda el viaje

### Cómo iniciar el servicio:

```kotlin
// En tu DashboardActivity o Application
import android.content.Intent
import android.os.Build
import com.roxana.app.data.services.DrivingDetectionService

// Iniciar el servicio cuando la app arranca
val serviceIntent = Intent(this, DrivingDetectionService::class.java)
if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
    startForegroundService(serviceIntent)
} else {
    startService(serviceIntent)
}
```

### Recibir notificaciones de conducción:

```kotlin
// En tu Activity o Fragment
private val drivingReceiver = object : BroadcastReceiver() {
    override fun onReceive(context: Context?, intent: Intent?) {
        when (intent?.action) {
            "com.roxana.app.ACTION_DRIVING_STARTED" -> {
                val startTime = intent.getLongExtra("start_time", 0L)
                Log.d("SIAC", "🚗 Conducción iniciada!")
                // Activar monitoreo de BPM aquí
            }
            "com.roxana.app.ACTION_DRIVING_STOPPED" -> {
                val duration = intent.getLongExtra("duration", 0L)
                val distance = intent.getFloatExtra("distance", 0f)
                Log.d("SIAC", "🛑 Conducción detenida. Duración: $duration ms, Distancia: $distance km")
                // Guardar el viaje aquí
            }
        }
    }
}

// Registrar el receiver
override fun onResume() {
    super.onResume()
    val filter = IntentFilter().apply {
        addAction("com.roxana.app.ACTION_DRIVING_STARTED")
        addAction("com.roxana.app.ACTION_DRIVING_STOPPED")
    }
    registerReceiver(drivingReceiver, filter)
}

override fun onPause() {
    super.onPause()
    unregisterReceiver(drivingReceiver)
}
```

---

## ✅ **2. LOCALIZADOR DE ÁREAS DE DESCANSO**

### ¿Qué hace?
Busca lugares cercanos donde el conductor puede detenerse (gasolineras, estacionamientos, áreas de descanso) usando Google Places API.

### Archivos creados:
- `RestAreaFinder.kt` - Helper para buscar lugares cercanos

### ¿Cómo usar?

```kotlin
import com.google.android.gms.maps.model.LatLng
import com.roxana.app.data.services.RestAreaFinder

// Crear instancia
val finder = RestAreaFinder(context)

// Buscar áreas de descanso cercanas
lifecycleScope.launch {
    val currentLocation = LatLng(19.4326, -99.1332) // Tu ubicación actual
    val restAreas = finder.findNearbyRestAreas(currentLocation, radiusMeters = 5000)
    
    // Mostrar los lugares encontrados
    restAreas.forEach { area ->
        println("${area.name} - ${area.getFormattedDistance()} - ${area.type}")
    }
    
    // Navegar al más cercano
    if (restAreas.isNotEmpty()) {
        val navigationIntent = finder.getNavigationIntent(restAreas.first())
        startActivity(navigationIntent)
    }
}
```

### **IMPORTANTE: Configurar Google Places API**

1. Ve a [Google Cloud Console](https://console.cloud.google.com/)
2. Crea un proyecto o usa uno existente
3. Habilita "Places API"
4. Genera una API Key
5. Reemplaza `TU_API_KEY_AQUI` en:
   - `RestAreaFinder.kt` línea 19
   - `AndroidManifest.xml` línea 48

### Ejemplo de integración en MapFragment:

```kotlin
// Botón para buscar áreas de descanso
binding.btnFindRestArea.setOnClickListener {
    showLoadingDialog()
    
    lifecycleScope.launch {
        val currentLocation = getCurrentLocation() // Obtener ubicación actual
        val restAreas = restAreaFinder.findNearbyRestAreas(currentLocation)
        
        hideLoadingDialog()
        
        if (restAreas.isEmpty()) {
            Toast.makeText(context, "No se encontraron lugares cercanos", Toast.LENGTH_SHORT).show()
            return@launch
        }
        
        // Mostrar en un diálogo o lista
        showRestAreasDialog(restAreas)
    }
}

private fun showRestAreasDialog(areas: List<RestArea>) {
    val items = areas.map { 
        "${it.name}\n${it.address}\n${it.getFormattedDistance()} - ${it.getEstimatedMinutes()} min"
    }.toTypedArray()
    
    AlertDialog.Builder(requireContext())
        .setTitle("Lugares Cercanos")
        .setItems(items) { _, which ->
            val selectedArea = areas[which]
            // Navegar al lugar seleccionado
            val intent = restAreaFinder.getNavigationIntent(selectedArea)
            startActivity(intent)
        }
        .show()
}
```

---

## ✅ **3. PERFIL DE CONDUCTOR MEJORADO**

### ¿Qué hace?
Extiende el perfil del usuario con información médica crítica para paramédicos en caso de emergencia.

### Archivos creados:
- `DriverProfile.kt` - Modelo de datos médicos
- `DriverProfileRepository.kt` - Repositorio para gestionar el perfil

### Campos incluidos:
- **Básicos**: Edad, tipo de sangre, peso, altura
- **Médicos**: Condiciones (hipertensión, diabetes, epilepsia, etc.)
- **Medicamentos**: Qué toma y si afectan la conducción
- **Alergias**: Medicamentosas y alimentarias
- **Contacto médico**: Doctor y aseguradora
- **Conducción**: Años de experiencia, tipo de licencia

### ¿Cómo usar?

```kotlin
import com.roxana.app.database.models.DriverProfile
import com.roxana.app.database.repository.DriverProfileRepository

val repository = DriverProfileRepository()

// Crear/actualizar perfil
lifecycleScope.launch {
    val profile = DriverProfile().apply {
        userId = currentUserId
        age = 35
        bloodType = "O+"
        weight = 75f
        height = 175f
        hasHypertension = true
        currentMedications = "Losartán 50mg"
        medicationAffectsDriving = false
        allergies = "Penicilina"
        emergencyDoctorName = "Dr. Juan Pérez"
        emergencyDoctorPhone = "5512345678"
        restingHeartRate = 70
        maxSafeHeartRate = 160
        yearsOfExperience = 10
        licenseType = "B"
        professionalDriver = false
    }
    
    repository.saveProfile(profile)
}

// Obtener perfil
lifecycleScope.launch {
    repository.getProfile(userId).collect { profile ->
        profile?.let {
            println("Tipo de sangre: ${it.bloodType}")
            println("Medicamentos: ${it.currentMedications}")
        }
    }
}
```

### Integración en ProfileFragment:

Agrega un botón para editar el perfil médico completo:

```kotlin
binding.btnEditMedicalProfile.setOnClickListener {
    showMedicalProfileDialog()
}

private fun showMedicalProfileDialog() {
    // Crear diálogo con todos los campos
    // o abrir una Activity dedicada con formulario completo
}
```

---

## ✅ **4. HISTORIAL DE VIAJES CON REPORTES**

### ¿Qué hace?
Registra cada viaje del conductor con métricas detalladas de salud y seguridad, y permite generar reportes PDF/texto para compartir.

### Archivos creados:
- `DrivingTrip.kt` - Modelo de datos del viaje
- `DrivingTripRepository.kt` - Repositorio para gestionar viajes
- `DrivingHistoryViewModel.kt` - ViewModel para la UI
- `DrivingHistoryActivity.kt` - Pantalla de historial
- `TripsAdapter.kt` - Adaptador para RecyclerView
- `activity_driving_history.xml` - Layout de la pantalla
- `item_trip.xml` - Layout de cada viaje

### ¿Cómo guardar un viaje?

```kotlin
import com.roxana.app.ui.viewmodel.DrivingHistoryViewModel

val viewModel: DrivingHistoryViewModel by viewModels()

// Iniciar viaje (cuando se detecta conducción)
val tripId = viewModel.startTrip(
    userId = currentUserId,
    startLat = 19.4326,
    startLng = -99.1332
)

// Durante el viaje, registra métricas de BPM
var totalBPM = 0
var readingsCount = 0
var maxBPM = 0
var minBPM = 999
var fatigueAlerts = 0
var criticalAlerts = 0

// ... monitorear BPM continuamente ...

// Finalizar viaje (cuando se detiene)
viewModel.finishTrip(
    tripId = tripId,
    endLat = 19.7026,
    endLng = -99.3433,
    distanceKm = 45.2f,
    avgHR = totalBPM / readingsCount,
    maxHR = maxBPM,
    minHR = minBPM,
    fatigueAlerts = fatigueAlerts,
    mildFatigue = fatigueAlerts - criticalAlerts,
    criticalFatigue = criticalAlerts,
    emergencyCalled = false
)
```

### Abrir historial:

```kotlin
// En ProfileFragment o Dashboard
binding.btnViewHistory.setOnClickListener {
    val intent = Intent(requireContext(), DrivingHistoryActivity::class.java)
    startActivity(intent)
}
```

### Generar reporte de un viaje:

```kotlin
val report = viewModel.generateTripReport(trip)

// Compartir
val shareIntent = Intent().apply {
    action = Intent.ACTION_SEND
    putExtra(Intent.EXTRA_TEXT, report)
    type = "text/plain"
}
startActivity(Intent.createChooser(shareIntent, "Compartir reporte vía"))
```

---

## 🔧 **INTEGRACIÓN COMPLETA - EJEMPLO**

Aquí está cómo integrar todas las características en tu `DashboardActivity`:

```kotlin
class DashboardActivity : AppCompatActivity() {
    
    private val drivingViewModel: DrivingHistoryViewModel by viewModels()
    private lateinit var restAreaFinder: RestAreaFinder
    private var currentTripId: String? = null
    
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        
        // 1. Iniciar servicio de detección de conducción
        startDrivingDetectionService()
        
        // 2. Inicializar localizador de áreas de descanso
        restAreaFinder = RestAreaFinder(this)
        
        // 3. Registrar receiver para eventos de conducción
        registerDrivingReceiver()
    }
    
    private fun startDrivingDetectionService() {
        val serviceIntent = Intent(this, DrivingDetectionService::class.java)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            startForegroundService(serviceIntent)
        } else {
            startService(serviceIntent)
        }
    }
    
    private fun registerDrivingReceiver() {
        val filter = IntentFilter().apply {
            addAction("com.roxana.app.ACTION_DRIVING_STARTED")
            addAction("com.roxana.app.ACTION_DRIVING_STOPPED")
        }
        
        registerReceiver(drivingBroadcastReceiver, filter)
    }
    
    private val drivingBroadcastReceiver = object : BroadcastReceiver() {
        override fun onReceive(context: Context?, intent: Intent?) {
            when (intent?.action) {
                "com.roxana.app.ACTION_DRIVING_STARTED" -> {
                    onDrivingStarted()
                }
                "com.roxana.app.ACTION_DRIVING_STOPPED" -> {
                    val distance = intent.getFloatExtra("distance", 0f)
                    onDrivingStopped(distance)
                }
            }
        }
    }
    
    private fun onDrivingStarted() {
        Toast.makeText(this, "🚗 Conducción detectada - Monitoreando", Toast.LENGTH_LONG).show()
        
        // Iniciar nuevo viaje
        getCurrentLocation { lat, lng ->
            currentTripId = drivingViewModel.startTrip(
                userId = getCurrentUserId(),
                startLat = lat,
                startLng = lng
            )
        }
        
        // Activar monitoreo intensivo de BPM desde el reloj
        // ... tu código existente ...
    }
    
    private fun onDrivingStopped(distanceKm: Float) {
        Toast.makeText(this, "🛑 Conducción detenida", Toast.LENGTH_LONG).show()
        
        // Finalizar viaje con las métricas acumuladas
        currentTripId?.let { tripId ->
            getCurrentLocation { lat, lng ->
                drivingViewModel.finishTrip(
                    tripId = tripId,
                    endLat = lat,
                    endLng = lng,
                    distanceKm = distanceKm,
                    avgHR = calculateAverageBPM(),
                    maxHR = getMaxBPM(),
                    minHR = getMinBPM(),
                    fatigueAlerts = getFatigueAlertCount(),
                    mildFatigue = getMildFatigueCount(),
                    criticalFatigue = getCriticalFatigueCount(),
                    emergencyCalled = wasEmergencyCalled()
                )
            }
        }
        
        currentTripId = null
    }
    
    // Botón para buscar área de descanso cuando hay fatiga
    fun onFindRestAreaClick() {
        showLoadingDialog()
        
        lifecycleScope.launch {
            getCurrentLocation { lat, lng ->
                val location = LatLng(lat, lng)
                val restAreas = restAreaFinder.findNearbyRestAreas(location, 5000)
                
                hideLoadingDialog()
                
                if (restAreas.isNotEmpty()) {
                    showRestAreasDialog(restAreas)
                } else {
                    Toast.makeText(this, "No se encontraron lugares cercanos", Toast.LENGTH_SHORT).show()
                }
            }
        }
    }
    
    override fun onDestroy() {
        super.onDestroy()
        unregisterReceiver(drivingBroadcastReceiver)
    }
}
```

---

## 📋 **CHECKLIST DE IMPLEMENTACIÓN**

### ✅ Base de datos
- [x] Modelos creados (DrivingTrip, DriverProfile)
- [x] Repositorios creados
- [x] RealmDatabase actualizado con nuevos schemas

### ✅ Servicios
- [x] DrivingDetectionService implementado
- [x] RestAreaFinder implementado
- [x] Registrado en AndroidManifest.xml

### ✅ UI
- [x] DrivingHistoryActivity creada
- [x] Layouts creados
- [x] ViewModel creado

### ⚠️ Pendiente (debes hacer tú)
- [ ] Configurar Google Places API Key
- [ ] Agregar botón en Dashboard para abrir historial
- [ ] Agregar botón "Buscar lugar de descanso" cuando hay fatiga
- [ ] Integrar detección de conducción en DashboardActivity
- [ ] Agregar formulario completo de perfil médico en ProfileFragment
- [ ] Probar en un auto real

---

## 🚀 **PRÓXIMOS PASOS SUGERIDOS**

1. **Notificaciones mejoradas**: Cuando se detecte fatiga crítica, sugerir el lugar de descanso más cercano automáticamente

2. **Modo de emergencia integrado**: Si hay fatiga crítica y el conductor no responde, llamar automáticamente a contactos de emergencia

3. **Dashboard de flota empresarial**: Para empresas de transporte, un panel web donde ver todos los conductores en tiempo real

4. **Integración con seguros**: Exportar datos para descuentos por conducción segura

5. **Alertas proactivas**: "Llevas 3 horas conduciendo, busca un descanso en 30 minutos"

---

## 📞 **SOPORTE**

Si tienes dudas sobre la implementación, revisa los comentarios en el código de cada archivo. Todos los archivos están bien documentados.

**¡Tu app SIAC ahora es una herramienta profesional de asistencia en conducción! 🚗💪**
