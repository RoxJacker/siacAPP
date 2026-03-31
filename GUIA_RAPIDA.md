# 🎯 **GUÍA RÁPIDA DE USO - SIAC**

## Integración Super Simple en 5 Pasos

### Paso 1: Inicializar en DashboardActivity

```kotlin
class DashboardActivity : AppCompatActivity() {
    
    private lateinit var drivingManager: DrivingAssistanceManager
    
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_dashboard)
        
        // 1. Obtener userId de las preferencias
        val prefs = getSharedPreferences("session", MODE_PRIVATE)
        val userId = prefs.getString("user_id", "") ?: ""
        
        // 2. Crear el manager
        drivingManager = DrivingAssistanceManager(this, this, userId)
        
        // 3. Configurar listener
        drivingManager.setDrivingListener(object : DrivingAssistanceManager.DrivingListener {
            override fun onDrivingStarted() {
                // Se detectó que empezó a conducir
                showNotification("🚗 Conducción detectada - Monitoreando tu salud")
            }
            
            override fun onDrivingStopped(trip: DrivingTrip) {
                // Terminó de conducir - viaje guardado automáticamente
                val score = trip.safetyScore
                showNotification("✅ Viaje completado - Puntuación: $score/100")
            }
        })
        
        // 4. Inicializar (esto inicia TODO automáticamente)
        drivingManager.initialize()
    }
    
    override fun onDestroy() {
        super.onDestroy()
        drivingManager.cleanup()
    }
}
```

### Paso 2: Enviar lecturas de BPM al Manager

En el lugar donde recibes los datos del reloj:

```kotlin
// Cuando recibes un BPM del reloj
private fun onHeartRateReceived(bpm: Int, fatigueLevel: String) {
    // Registrar el BPM en el viaje actual
    drivingManager.recordHeartRate(bpm)
    
    // Si hay fatiga, registrarla
    if (fatigueLevel != "normal") {
        drivingManager.recordFatigueAlert(isCritical = fatigueLevel == "critica")
    }
    
    // Si hay fatiga crítica, buscar lugar para descansar
    if (fatigueLevel == "critica") {
        ofrecerLugarDescanso()
    }
}
```

### Paso 3: Ofrecer Lugares de Descanso

```kotlin
private fun ofrecerLugarDescanso() {
    lifecycleScope.launch {
        // Obtener ubicación actual
        val location = getCurrentLocation() // Tu método para obtener ubicación
        
        // Buscar lugares cercanos
        val restAreas = drivingManager.findNearbyRestAreas(location)
        
        if (restAreas.isNotEmpty()) {
            val closest = restAreas.first()
            
            // Mostrar diálogo
            AlertDialog.Builder(this@DashboardActivity)
                .setTitle("⚠️ Fatiga Detectada")
                .setMessage(
                    "Te recomendamos detenerte.\n\n" +
                    "Lugar más cercano:\n" +
                    "${closest.name}\n" +
                    "${closest.getFormattedDistance()} - ${closest.getEstimatedMinutes()} min"
                )
                .setPositiveButton("Navegar") { _, _ ->
                    val intent = drivingManager.getNavigationIntent(closest)
                    startActivity(intent)
                }
                .setNegativeButton("Después", null)
                .show()
        }
    }
}
```

### Paso 4: Agregar Botón de Historial

En tu ProfileFragment o Dashboard, agrega:

```kotlin
binding.btnViewHistory.setOnClickListener {
    val intent = Intent(requireContext(), DrivingHistoryActivity::class.java)
    startActivity(intent)
}
```

### Paso 5: Configurar Perfil Médico

```kotlin
binding.btnEditMedicalProfile.setOnClickListener {
    mostrarDialogoPerfilMedico()
}

private fun mostrarDialogoPerfilMedico() {
    // Crear LinearLayout con campos
    val layout = LinearLayout(requireContext()).apply {
        orientation = LinearLayout.VERTICAL
        setPadding(50, 20, 50, 20)
    }
    
    val etAge = EditText(requireContext()).apply {
        hint = "Edad"
        inputType = InputType.TYPE_CLASS_NUMBER
    }
    val etBloodType = EditText(requireContext()).apply {
        hint = "Tipo de sangre (ej: O+)"
    }
    val etMedications = EditText(requireContext()).apply {
        hint = "Medicamentos actuales"
    }
    
    layout.addView(etAge)
    layout.addView(etBloodType)
    layout.addView(etMedications)
    
    AlertDialog.Builder(requireContext())
        .setTitle("Perfil Médico")
        .setView(layout)
        .setPositiveButton("Guardar") { _, _ ->
            lifecycleScope.launch {
                val profile = DriverProfile().apply {
                    age = etAge.text.toString().toIntOrNull() ?: 0
                    bloodType = etBloodType.text.toString()
                    currentMedications = etMedications.text.toString()
                    // ... más campos
                }
                
                drivingManager.saveDriverProfile(profile)
                Toast.makeText(context, "Perfil guardado", Toast.LENGTH_SHORT).show()
            }
        }
        .setNegativeButton("Cancelar", null)
        .show()
}
```

---

## ✅ **CHECKLIST FINAL**

- [ ] Agregué el `DrivingAssistanceManager` al Dashboard
- [ ] Llamé a `recordHeartRate()` cuando recibo BPM del reloj
- [ ] Llamé a `recordFatigueAlert()` cuando hay fatiga
- [ ] Agregué botón para buscar lugares de descanso
- [ ] Agregué botón para ver historial de viajes
- [ ] Configuré Google Places API Key en `RestAreaFinder.kt`
- [ ] Probé en un auto real

---

## 🚨 **IMPORTANTE: Configurar API Key**

1. Ve a: https://console.cloud.google.com/
2. Crea proyecto → Habilita "Places API"
3. Genera API Key
4. Abre `RestAreaFinder.kt` línea 19
5. Reemplaza `"TU_API_KEY_AQUI"` con tu API Key real

---

## 🎉 **¡Listo!**

Con estos 5 pasos, tu app SIAC ahora:
- ✅ Detecta automáticamente cuando conduces
- ✅ Registra cada viaje con métricas de salud
- ✅ Busca lugares cercanos cuando hay fatiga
- ✅ Genera reportes profesionales
- ✅ Guarda historial completo

**¡Tu Sistema Inteligente de Asistencia en Conducción está completo! 🚗💪**
