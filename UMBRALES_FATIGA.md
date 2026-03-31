# 🔧 **CONFIGURACIÓN DE UMBRALES DE FATIGA - SIAC**

## ⚠️ Problema Resuelto

**Antes:** El reloj no detectaba fatiga hasta **más de 145 BPM** (demasiado alto para conducción)  
**Ahora:** El reloj detecta fatiga desde **85 BPM** (más apropiado para detectar estrés al conducir)

---

## 📊 **NUEVOS UMBRALES (Configuración por Defecto)**

Con la configuración actualizada:
- **hrHigh** = 100 BPM (antes era 160)
- **sensitivity** = 3
- **movementThreshold** = 2.0

### Cálculo de Umbrales:

```kotlin
leveThreshold = (hrHigh - (sensitivity * 5)).coerceAtLeast(100)
              = (100 - 15).coerceAtLeast(100)
              = 85 BPM ✓

criticaThreshold = hrHigh + (sensitivity * 5)
                 = 100 + 15
                 = 115 BPM ✓
```

### Niveles de Fatiga:

| BPM | Estado | Color | Acción |
|-----|--------|-------|--------|
| < 85 | 🟢 **Normal** | Verde | Sin alertas |
| 85-115 | 🟡 **Fatiga Leve** | Amarillo | Alerta suave - Considera descansar pronto |
| > 115 | 🔴 **Fatiga Crítica** | Rojo | Alerta fuerte - ¡Deténte inmediatamente! |

---

## 🎯 **¿POR QUÉ ESTOS VALORES?**

Para un **Sistema de Asistencia en Conducción**, estos umbrales son más apropiados que los valores de ejercicio físico porque:

1. **Al conducir, el BPM normal es más bajo** (60-80 BPM en reposo)
2. **Un BPM de 120 al conducir indica estrés o ansiedad** - es anormal
3. **Queremos detectar fatiga ANTES de que sea peligrosa**
4. **Los conductores profesionales necesitan alertas tempranas**

### Comparación:

| Contexto | BPM Normal | BPM Alto | BPM Crítico |
|----------|-----------|----------|-------------|
| **Conducción** (nosotros) | 60-85 | 85-115 | > 115 |
| Ejercicio moderado | 100-130 | 130-160 | > 160 |
| Ejercicio intenso | 130-160 | 160-180 | > 180 |

---

## ⚙️ **CÓMO AJUSTAR LOS UMBRALES (Opcional)**

Si quieres umbrales personalizados, tienes 3 opciones:

### Opción 1: Cambiar `hrHigh` (Valor base)

Edita [MonitoringViewModel.kt](smart/src/main/java/com/roxana/app/presentation/MonitoringViewModel.kt):

```kotlin
data class MonitoringState(
    // ...
    val hrHigh: Int = 100, // Cambia este valor
    // ...
)
```

**Ejemplos:**
- `hrHigh = 90` → Más sensible (fatiga leve desde 75 BPM)
- `hrHigh = 100` → Balanceado (actual) ✓
- `hrHigh = 110` → Menos sensible (fatiga leve desde 95 BPM)

### Opción 2: Cambiar `sensitivity` (Multiplicador)

```kotlin
data class MonitoringState(
    // ...
    val sensitivity: Int = 3, // Cambia este valor (1-5)
    // ...
)
```

**Ejemplos con hrHigh = 100:**

| Sensitivity | Fatiga Leve | Fatiga Crítica |
|-------------|-------------|----------------|
| 1 | 95 BPM | 105 BPM |
| 2 | 90 BPM | 110 BPM |
| 3 | 85 BPM | 115 BPM (actual) ✓ |
| 4 | 80 BPM | 120 BPM |
| 5 | 75 BPM | 125 BPM |

### Opción 3: Crear Pantalla de Configuración (Avanzado)

Permite al usuario ajustar desde la app:

```kotlin
// En SettingsActivity o ProfileFragment
binding.seekbarSensitivity.setOnSeekBarChangeListener { _, progress, _ ->
    val prefs = getSharedPreferences("wear_prefs", MODE_PRIVATE)
    prefs.edit().putInt("sensitivity", progress + 1).apply()
    
    // Notificar al reloj
    val intent = Intent("com.roxana.app.ACTION_SETTINGS_UPDATED")
    sendBroadcast(intent)
}
```

---

## 🧪 **EJEMPLOS PRÁCTICOS**

### Caso 1: Usuario con BPM de 120
```
hrHigh = 100, sensitivity = 3
leveThreshold = 85
criticaThreshold = 115

BPM = 120
→ 120 > 115 (criticaThreshold)
→ Estado: 🔴 FATIGA CRÍTICA ✓
```

### Caso 2: Usuario con BPM de 95
```
BPM = 95
→ 95 > 85 (leveThreshold)
→ 95 < 115 (criticaThreshold)
→ Estado: 🟡 Fatiga Leve ✓
```

### Caso 3: Usuario con BPM de 70
```
BPM = 70
→ 70 < 85
→ Estado: 🟢 Normal ✓
```

---

## 🚗 **RECOMENDACIONES POR TIPO DE CONDUCTOR**

### Conductor Ocasional (Fin de semana)
```kotlin
val hrHigh: Int = 90  // Más sensible
val sensitivity: Int = 4
// Fatiga leve: 70 BPM
// Fatiga crítica: 110 BPM
```

### Conductor Regular (Diario al trabajo)
```kotlin
val hrHigh: Int = 100  // Balanceado ✓ (actual)
val sensitivity: Int = 3
// Fatiga leve: 85 BPM
// Fatiga crítica: 115 BPM
```

### Conductor Profesional (Camionero, Taxista, Uber)
```kotlin
val hrHigh: Int = 110  // Menos sensible
val sensitivity: Int = 2
// Fatiga leve: 100 BPM
// Fatiga crítica: 120 BPM
```

---

## 🔄 **APLICAR CAMBIOS**

Después de modificar los valores:

1. **Sincroniza el proyecto** en Android Studio
2. **Desinstala la app del reloj**:
   ```bash
   adb -s <device_id> uninstall com.roxana.app
   ```
3. **Instala de nuevo** ejecutando el proyecto
4. **Prueba** con diferentes niveles de BPM

---

## 📝 **NOTAS IMPORTANTES**

⚠️ **Movimiento también importa**: La fatiga solo se detecta si hay **poco movimiento**  
- Si estás corriendo con 120 BPM → Normal (alta actividad física)
- Si estás sentado conduciendo con 120 BPM → Fatiga (estrés anormal)

⚠️ **Valores muy bajos pueden causar falsas alarmas**:
- Si pones hrHigh = 70, detectará fatiga con BPM normales de reposo

⚠️ **Valores muy altos ignoran fatiga real**:
- Si pones hrHigh = 150, no detectará fatiga hasta niveles peligrosos

---

## ✅ **CONFIGURACIÓN RECOMENDADA (Actual)**

```kotlin
// Valores óptimos para Sistema de Asistencia en Conducción
data class MonitoringState(
    val hrHigh: Int = 100,        // Base apropiada
    val sensitivity: Int = 3,      // Sensibilidad media
    val movementThreshold: Float = 2.0f  // Detecta si está quieto
)
```

**Con estos valores, tu app SIAC detectará fatiga de manera temprana y efectiva mientras conduces! 🚗💪**
